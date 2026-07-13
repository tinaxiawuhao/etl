package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatMessage;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.enums.AiEtlStage;
import com.nxin.framework.mapper.ai.AiChatMessageMapper;
import com.nxin.framework.service.ai.capability.AiCapabilityRegistry;
import com.nxin.framework.service.ai.capability.AiToolCall;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolResult;
import com.nxin.framework.service.ai.intent.AiIntentResolveService;
import com.nxin.framework.service.ai.orchestration.AiAgentOrchestrationService;
import com.nxin.framework.service.ai.semantic.AiSemanticStateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
public class AiChatStreamService {
    private static final int MAX_PUBLISHED_SUGGESTIONS = 10;
    private static final int MAX_PUBLISHED_TEXT_LENGTH = 160;
    private static final String PREFLIGHT_MEMORY_TYPE = "ai_preflight_confirmation";

    @Autowired
    private AiChatSessionService sessionService;
    @Autowired
    private AiChatMessageMapper messageMapper;
    @Autowired
    private AiAssistantService assistantService;
    @Autowired
    private AiCanvasXmlValidator canvasXmlValidator;
    @Autowired
    private BusinessModelService businessModelService;
    @Autowired
    private AiEtlOrchestratorService etlOrchestratorService;
    @Autowired
    private AiFlowPlanningService flowPlanningService;
    @Autowired
    private CanvasGenerationService canvasGenerationService;
    @Autowired
    private ComponentConfigurationRequirementService componentConfigurationRequirementService;
    @Autowired
    private CanvasPatchGenerationService canvasPatchGenerationService;
    @Autowired
    private CanvasPatchValidator canvasPatchValidator;
    @Autowired
    private AiConversationIntentClassifier conversationIntentClassifier;
    @Autowired(required = false)
    private AiCapabilityRegistry capabilityRegistry;
    @Autowired(required = false)
    private AiPreflightClassifier preflightClassifier;
    @Autowired(required = false)
    private AiAgentOrchestrationService aiAgentOrchestrationService;
    private AiSemanticStateService semanticStateService;
    @Autowired(required = false)
    private AiIntentResolveService intentResolveService;
    @Autowired(required = false)
    private CanvasSnapshotService canvasSnapshotService;
    @Autowired
    private ObjectMapper objectMapper;

    public void chat(AiChatDtos.Chat request, SseEmitter emitter) {
        AiLlmUsageTracker.begin(
                request == null ? null : request.getRequestId(),
                request == null ? null : request.getSessionId(),
                request == null ? null : request.getShellId()
        );
        try {
            doChat(request, emitter);
        } finally {
            logLlmUsage(AiLlmUsageTracker.finish());
        }
    }

    private void doChat(AiChatDtos.Chat request, SseEmitter emitter) {
        if (request.getSessionId() == null || request.getShellId() == null) {
            chatWithoutCanvas(request, emitter);
            return;
        }

        AiChatMessage assistantMessage = null;
        try {
            AiChatSession session = sessionService.requireOwnedSession(request.getSessionId());
            if (!Objects.equals(session.getShellId(), request.getShellId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "会话与目标脚本不一致");
            }
            applyPreflightAnswer(request);

            if (AiScopeResolver.isNodeScoped(request) || AiScopeResolver.isNodeSession(session)) {
                if (!AiScopeResolver.isNodeSession(session)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "节点对话必须使用节点级 AI 会话");
                }
                log.info("节点级AI会话开始 requestId={}, sessionId={}, shellId={}, componentType={}, message={}",
                        request.getRequestId(), session.getId(), session.getShellId(), session.getComponentType(), request.getMessage());
                insertMessage(session, request, "user", request.getMessage(), "completed");
                assistantMessage = insertMessage(session, request, "assistant", "", "streaming");
                if (completePreflightCancellationIfNeeded(request, assistantMessage, emitter)) {
                    return;
                }
                long nodeContextStart = System.currentTimeMillis();
                Map<String, Object> nodeContext = nodeContext(request);
                log.info("节点级AI耗时 requestId={}, stage=node_context, elapsedMs={}",
                        request.getRequestId(), System.currentTimeMillis() - nodeContextStart);
                if (log.isInfoEnabled()) {
                    log.info("节点级AI nodeContext 诊断 requestId={}, componentType={}, form={}, formKeys={}",
                            request.getRequestId(),
                            nodeContext == null ? null : nodeContext.get("componentType"),
                            nodeContext == null ? null : nodeContext.get("form"),
                            nodeContext == null || !(nodeContext.get("form") instanceof Map<?, ?> formMap)
                                    ? List.of()
                                    : new java.util.ArrayList<>(formMap.keySet()));
                }
                long preflightStart = System.currentTimeMillis();
                if (completePreflightIfNeeded(session, request, nodeContext, assistantMessage, emitter, true)) {
                    log.info("节点级AI耗时 requestId={}, stage=preflight, elapsedMs={}",
                            request.getRequestId(), System.currentTimeMillis() - preflightStart);
                    return;
                }
                log.info("节点级AI耗时 requestId={}, stage=preflight, elapsedMs={}",
                        request.getRequestId(), System.currentTimeMillis() - preflightStart);
                long semanticStart = System.currentTimeMillis();
                Map<String, Object> semanticState = intentResolveService == null
                        ? updateSemanticState(session, request, nodeContext)
                        : snapshotSemanticState(session, true);
                log.info("节点级AI耗时 requestId={}, stage=semantic_state, elapsedMs={}",
                        request.getRequestId(), System.currentTimeMillis() - semanticStart);
                nodeContext = enrichNodeContext(nodeContext, semanticState);
                long agentStart = System.currentTimeMillis();
                AiToolResult toolResult = tryNodeAgentCapability(session, request, nodeContext, semanticState);
                log.info("节点级AI耗时 requestId={}, stage=agent_runtime, elapsedMs={}",
                        request.getRequestId(), System.currentTimeMillis() - agentStart);
                if (toolResult != null) {
                    completeNodeToolResult(session, request, nodeContext, assistantMessage, toolResult, emitter);
                    return;
                }
                if (completeNodeClarificationIfPossible(session, request, nodeContext, assistantMessage, emitter)) {
                    return;
                }
                completeNodeToolMiss(session, assistantMessage, emitter);
                complete(assistantMessage);
                completeStream(emitter);
                return;
            }

            if (!isSystemAction(request)) {
                insertMessage(session, request, "user", request.getMessage(), "completed");
            }
            assistantMessage = insertMessage(session, request, "assistant", "", "streaming");
            if (completePreflightCancellationIfNeeded(request, assistantMessage, emitter)) {
                return;
            }
            applyClarificationAnswer(request);
            if (completePreflightIfNeeded(session, request, shellContext(session, request), assistantMessage, emitter, false)) {
                return;
            }
            if (tryApplyFlowToCanvas(session, request, assistantMessage, emitter)) {
                return;
            }
            if (tryRunFlowRepair(session, request, assistantMessage, emitter)) {
                return;
            }
            AiToolResult shellToolResult = tryShellCapability(session, request);
            if (shellToolResult != null) {
                completeShellToolResult(session, assistantMessage, shellToolResult, request, emitter);
                return;
            }
            AiEtlOrchestratorService.OrchestrationResult orchestration =
                    prepareEtlOrchestration(session, request);
            sendStageProgress(emitter, session, orchestration);
            if (shouldUseCanvasPatch(request) && canvasPatchGenerationService != null) {
                AiAssistantService.AiResponse patchResponse =
                        canvasPatchGenerationService.generatePatch(session, request);
                if (patchResponse.promptVersions() != null) {
                    assistantMessage.setPromptVersions(patchResponse.promptVersions());
                }
                if (patchResponse.text() != null && !patchResponse.text().isBlank()) {
                    assistantMessage.setContent(patchResponse.text());
                    sendResponseTextIfPresent(emitter, patchResponse);
                }
                handleResponse(session, assistantMessage, patchResponse, request, emitter);
                complete(assistantMessage);
                completeStream(emitter);
                return;
            }
            if (orchestration != null && orchestration.stage() == AiEtlStage.CONFIRM_TABLES
                    && canvasGenerationService != null) {
                AiAssistantService.AiResponse refinedCanvas =
                        canvasGenerationService.refineWithConfirmedFields(session, request);
                if (refinedCanvas.text() != null && !refinedCanvas.text().isEmpty()) {
                    assistantMessage.setContent(refinedCanvas.text());
                    sendResponseTextIfPresent(emitter, refinedCanvas);
                }
                if (refinedCanvas.promptVersions() != null) {
                    assistantMessage.setPromptVersions(refinedCanvas.promptVersions());
                }
                handleResponse(session, assistantMessage, refinedCanvas, request, emitter);
                complete(assistantMessage);
                completeStream(emitter);
                return;
            }
            if (orchestration != null && orchestration.stage() == AiEtlStage.CONFIRM_FIELDS
                    && canvasGenerationService != null) {
                AiAssistantService.AiResponse refinedCanvas =
                        canvasGenerationService.refineWithConfirmedFields(session, request);
                if (refinedCanvas.text() != null && !refinedCanvas.text().isEmpty()) {
                    assistantMessage.setContent(refinedCanvas.text());
                    sendResponseTextIfPresent(emitter, refinedCanvas);
                }
                if (refinedCanvas.promptVersions() != null) {
                    assistantMessage.setPromptVersions(refinedCanvas.promptVersions());
                }
                handleResponse(session, assistantMessage, refinedCanvas, request, emitter);
                complete(assistantMessage);
                completeStream(emitter);
                return;
            }
            if (orchestration != null && orchestration.stage() == AiEtlStage.PLAN_FLOW
                    && flowPlanningService != null) {
                Map<String, Object> reusedFlowPlan = flowPlanFromContext(request);
                AiAssistantService.AiResponse planResponse = reusedFlowPlan == null
                        ? flowPlanningService.plan(request, session.getShellCategory())
                        : new AiAssistantService.AiResponse("", "flow_plan", reusedFlowPlan, null);
                if (reusedFlowPlan == null) {
                    handleResponse(session, assistantMessage, planResponse, request, emitter);
                }
                if ("ask_clarification".equals(planResponse.commandType())) {
                    complete(assistantMessage);
                    completeStream(emitter);
                    return;
                }
                if ("flow_plan".equals(planResponse.commandType()) && canvasGenerationService != null) {
                    AiAssistantService.AiResponse configRequirements =
                            inspectComponentConfiguration(request, planResponse.commandPayload());
                    if (configRequirements != null) {
                        handleResponse(session, assistantMessage, configRequirements, request, emitter);
                    }
                    AiAssistantService.AiResponse canvasResponse =
                            canvasGenerationService.generate(session, request, planResponse.commandPayload());
                    if (canvasResponse.text() != null && !canvasResponse.text().isEmpty()) {
                        assistantMessage.setContent(canvasResponse.text());
                        sendResponseTextIfPresent(emitter, canvasResponse);
                    }
                    if (canvasResponse.promptVersions() != null) {
                        assistantMessage.setPromptVersions(canvasResponse.promptVersions());
                    }
                    handleResponse(session, assistantMessage, canvasResponse, request, emitter);
                    complete(assistantMessage);
                    completeStream(emitter);
                    return;
                }
            }

            AiAssistantService.AiResponse response =
                    assistantService.respond(request.getMessage(), session.getShellCategory(), request);
            if (response.text() != null && !response.text().isEmpty()) {
                assistantMessage.setContent(response.text());
                sendResponseTextIfPresent(emitter, response);
            }
            if (response.promptVersions() != null) {
                assistantMessage.setPromptVersions(response.promptVersions());
            }
            handleResponse(session, assistantMessage, response, request, emitter);
            complete(assistantMessage);
            completeStream(emitter);
        } catch (Exception error) {
            if (assistantMessage != null) {
                fail(assistantMessage, error);
            }
            try {
                send(emitter, "error", Map.of("message", safeMessage(error)));
            } catch (IOException ignored) {
                // 连接已关闭时只保留数据库失败状态。
            }
            completeStreamQuietly(emitter);
        }
    }

    private void logLlmUsage(AiLlmUsageTracker.Snapshot usage) {
        log.info("AI对话LLM调用统计 requestId={}, sessionId={}, shellId={}, callCount={}, inputTokens={}, outputTokens={}, totalTokens={}",
                usage.requestId(),
                usage.sessionId(),
                usage.shellId(),
                usage.callCount(),
                usage.inputTokens(),
                usage.outputTokens(),
                usage.totalTokens());
        for (AiLlmUsageTracker.CallSnapshot call : usage.calls()) {
            log.info("AI对话LLM调用明细 requestId={}, sessionId={}, shellId={}, index={}, purpose={}, inputTokens={}, outputTokens={}, totalTokens={}, systemPromptChars={}, userMessageChars={}, responseChars={}, systemPromptPreview={}, userMessagePreview={}, responsePreview={}",
                    usage.requestId(),
                    usage.sessionId(),
                    usage.shellId(),
                    call.index(),
                    call.purpose(),
                    call.inputTokens(),
                    call.outputTokens(),
                    call.totalTokens(),
                    call.systemPromptChars(),
                    call.userMessageChars(),
                    call.responseChars(),
                    call.systemPromptPreview(),
                    call.userMessagePreview(),
                    call.responsePreview());
        }
    }

    private void chatWithoutCanvas(AiChatDtos.Chat request, SseEmitter emitter) {
        try {
            applyPreflightAnswer(request);
            if (sendPreflightCancellationIfNeeded(request, emitter)) {
                return;
            }
            if (sendPreflightIfNeeded(request, emitter, false, Map.of())) {
                return;
            }
            applyClarificationAnswer(request);
            boolean shouldPlan = shouldPlanFlow(request);
            if (flowPlanningService == null && shouldPlan) {
                send(emitter, "error", Map.of("message", "AI 流程规划服务不可用，暂时无法生成流程草稿。"));
                completeStream(emitter);
                return;
            }
            if (flowPlanningService != null && shouldPlan) {
                AiAssistantService.AiResponse planResponse = flowPlanningService.plan(request, null);
                if ("ask_clarification".equals(planResponse.commandType())) {
                    send(emitter, "ask_clarification", planResponse.commandPayload());
                    completeStream(emitter);
                    return;
                }
                if ("flow_plan".equals(planResponse.commandType())) {
                    send(emitter, "flow_plan", planResponse.commandPayload());
                    send(emitter, "create_shell_request", buildCreateShellPayload(request, planResponse.commandPayload()));
                    completeStream(emitter);
                    return;
                }
            }
            AiAssistantService.AiResponse response =
                    assistantService.respond(request.getMessage(), null, request);
            sendResponseTextIfPresent(emitter, response);
            completeStream(emitter);
        } catch (Exception error) {
            try {
                send(emitter, "error", Map.of("message", safeMessage(error)));
            } catch (IOException ignored) {
                // 连接已关闭。
            }
            completeStreamQuietly(emitter);
        }
    }

    private Map<String, Object> buildCreateShellPayload(AiChatDtos.Chat request, Map<String, Object> flowPlan) {
        String shellCategory = String.valueOf(flowPlan.getOrDefault("shellCategory", "transform"));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("projectId", request.getProjectId());
        payload.put("name", request.getMessage().length() > 30
                ? request.getMessage().substring(0, 30)
                : request.getMessage());
        payload.put("shellCategory", shellCategory);
        payload.put("category", "job".equalsIgnoreCase(shellCategory) ? "1" : "2");
        payload.put("userMessage", request.getMessage());
        payload.put("reason", flowPlan.get("reason"));
        return payload;
    }

    private void handleResponse(AiChatSession session,
                                AiChatMessage assistantMessage,
                                AiAssistantService.AiResponse response,
                                AiChatDtos.Chat request,
                                SseEmitter emitter) throws IOException {
        if ("canvas_xml".equals(response.commandType()) && response.canvasXml() != null) {
            String xml = response.canvasXml();
            canvasXmlValidator.validate(xml, session.getShellCategory());
            assistantMessage.setExtractedXml(xml);
            assistantMessage.setCommandType("canvas_xml");
            Map<String, Object> payload = new LinkedHashMap<>(response.commandPayload() == null
                    ? Map.of()
                    : response.commandPayload());
            payload.put("sessionId", session.getId());
            payload.put("shellId", session.getShellId());
            payload.put("messageId", assistantMessage.getId());
            payload.put("baseShellVersion", request.getShellVersion() == null ? 0 : request.getShellVersion());
            payload.put("xml", xml);
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(payload));
            send(emitter, "canvas_xml", payload);
            return;
        }
        if ("ask_clarification".equals(response.commandType()) && response.commandPayload() != null) {
            assistantMessage.setCommandType("ask_clarification");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(response.commandPayload()));
            send(emitter, "ask_clarification", response.commandPayload());
            return;
        }
        if ("flow_plan".equals(response.commandType()) && response.commandPayload() != null) {
            assistantMessage.setCommandType("flow_plan");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(response.commandPayload()));
            send(emitter, "flow_plan", response.commandPayload());
            return;
        }
        if ("canvas_patch".equals(response.commandType()) && response.commandPayload() != null) {
            if (canvasPatchValidator != null) {
                canvasPatchValidator.validate(response.commandPayload(), currentCanvasGraph(request));
            }
            assistantMessage.setCommandType("canvas_patch");
            Map<String, Object> payload = new LinkedHashMap<>(response.commandPayload());
            payload.put("sessionId", session.getId());
            payload.put("shellId", session.getShellId());
            payload.put("messageId", assistantMessage.getId());
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(payload));
            send(emitter, "canvas_patch", payload);
            return;
        }
        if ("select_metadata_tables".equals(response.commandType()) && response.commandPayload() != null) {
            assistantMessage.setCommandType("select_metadata_tables");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(response.commandPayload()));
            send(emitter, "select_metadata_tables", response.commandPayload());
            return;
        }
        if ("select_metadata_fields".equals(response.commandType()) && response.commandPayload() != null) {
            assistantMessage.setCommandType("select_metadata_fields");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(response.commandPayload()));
            send(emitter, "select_metadata_fields", response.commandPayload());
            return;
        }
        if ("component_config_requirements".equals(response.commandType()) && response.commandPayload() != null) {
            assistantMessage.setCommandType("component_config_requirements");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(response.commandPayload()));
            send(emitter, "component_config_requirements", response.commandPayload());
            return;
        }
        if ("flow_repair_result".equals(response.commandType()) && response.commandPayload() != null) {
            assistantMessage.setCommandType("flow_repair_result");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(response.commandPayload()));
            send(emitter, "flow_repair_result", response.commandPayload());
            return;
        }
        if (response.commandType() == null && response.text() != null) {
            log.warn("AI 未生成画布 XML：commandType=null, shellId={}, textLength={}, textPreview={}",
                    session.getShellId(),
                    response.text().length(),
                    response.text().length() > 100
                            ? response.text().substring(0, 100) + "..."
                            : response.text());
        }
    }

    private AiChatMessage insertMessage(AiChatSession session,
                                        AiChatDtos.Chat request,
                                        String role,
                                        String content,
                                        String status) {
        AiChatMessage message = new AiChatMessage();
        message.setSessionId(session.getId());
        message.setRoundNo(session.getCurrentRound());
        message.setRequestId(request.getRequestId());
        message.setRole(role);
        message.setContent(content);
        message.setStatus(status);
        message.setCreateTime(LocalDateTime.now());
        message.setVersion(1);
        messageMapper.insert(message);
        return message;
    }

    private AiToolResult tryNodeAgentCapability(AiChatSession session,
                                                AiChatDtos.Chat request,
                                                Map<String, Object> nodeContext,
                                                Map<String, Object> semanticState) {
        AiToolContext context = new AiToolContext(session, request, nodeContext, semanticState);
        AiToolResult orchestrated = tryStandardOrchestration(context);
        if (orchestrated != null) {
            return orchestrated;
        }
        log.info("节点级AI标准编排未命中，拒绝回退旧链路 requestId={}, sessionId={}",
                request.getRequestId(), session.getId());
        return AiToolResult.text("当前节点没有命中可安全执行的标准 AI 能力。请换一种更明确的说法，例如查询字段、生成 SQL、改写 SQL、修改表单字段或配置字段映射。");
    }

    private AiToolResult tryShellCapability(AiChatSession session, AiChatDtos.Chat request) {
        if (capabilityRegistry == null) {
            log.info("全局AI能力路由跳过 requestId={}, reason=no_capability_router_or_registry",
                    request.getRequestId());
            return null;
        }
        Map<String, Object> semanticState = intentResolveService == null
                ? Map.of()
                : snapshotSemanticState(session, false);
        AiToolContext context = new AiToolContext(session, request, shellContext(session, request), semanticState);
        var definitions = capabilityRegistry.definitions(context);
        if (definitions == null || definitions.isEmpty()) {
            log.info("全局AI能力路由跳过 requestId={}, sessionId={}, reason=no_available_tools",
                    request.getRequestId(), session.getId());
            return null;
        }
        AiToolResult resolvedResult = tryStandardOrchestration(context, definitions);
        if (resolvedResult != null) {
            log.info("全局AI标准编排执行完成 requestId={}, sessionId={}, resultType={}",
                    request.getRequestId(), session.getId(), resolvedResult.type());
            return resolvedResult;
        }
        log.info("全局AI标准编排未产生结果 requestId={}, sessionId={}", request.getRequestId(), session.getId());
        return null;
    }

    private boolean tryApplyFlowToCanvas(AiChatSession session,
                                         AiChatDtos.Chat request,
                                         AiChatMessage assistantMessage,
                                         SseEmitter emitter) throws IOException {
        if (!"__APPLY_FLOW_TO_CANVAS__".equals(request.getMessage())) {
            return false;
        }
        Map<String, Object> flowPlan = flowPlanFromContext(request);
        if (flowPlan == null || canvasGenerationService == null) {
            return false;
        }
        AiAssistantService.AiResponse canvasResponse =
                canvasGenerationService.generate(session, request, flowPlan);
        if (canvasResponse.text() != null && !canvasResponse.text().isBlank()) {
            assistantMessage.setContent(canvasResponse.text());
            sendResponseTextIfPresent(emitter, canvasResponse);
        }
        if (canvasResponse.promptVersions() != null) {
            assistantMessage.setPromptVersions(canvasResponse.promptVersions());
        }
        handleResponse(session, assistantMessage, canvasResponse, request, emitter);
        complete(assistantMessage);
        completeStream(emitter);
        return true;
    }

    private boolean tryRunFlowRepair(AiChatSession session,
                                     AiChatDtos.Chat request,
                                     AiChatMessage assistantMessage,
                                     SseEmitter emitter) throws IOException {
        if (!"__RUN_FLOW_REPAIR__".equals(request.getMessage())) {
            return false;
        }
        if (capabilityRegistry == null) {
            return false;
        }
        Map<String, Object> flowPlan = flowPlanFromContext(request);
        if (flowPlan == null || flowPlan.isEmpty()) {
            return false;
        }
        Map<String, Object> arguments = new LinkedHashMap<>();
        arguments.put("flowPlan", flowPlan);
        if (request.getRepairActions() != null && !request.getRepairActions().isEmpty()) {
            arguments.put("repairActions", request.getRepairActions());
        }
        if (request.getRepairPlan() != null && !request.getRepairPlan().isEmpty()) {
            arguments.put("repairPlan", request.getRepairPlan());
        }
        Map<String, Object> semanticState = intentResolveService == null
                ? Map.of()
                : snapshotSemanticState(session, false);
        AiToolResult result = capabilityRegistry.execute(
                new AiToolCall("flow.run_repair", arguments, 1.0, "前端确认后执行流程修复动作"),
                new AiToolContext(session, request, shellContext(session, request), semanticState)
        );
        completeShellToolResult(session, assistantMessage, result, request, emitter);
        return true;
    }

    private AiToolResult tryStandardOrchestration(AiToolContext context) {
        if (capabilityRegistry == null) {
            return null;
        }
        List<AiToolDefinition> definitions = capabilityRegistry.definitions(context);
        return tryStandardOrchestration(context, definitions);
    }

    private AiToolResult tryStandardOrchestration(AiToolContext context,
                                                  List<AiToolDefinition> definitions) {
        if (aiAgentOrchestrationService == null || definitions == null || definitions.isEmpty()) {
            log.info("AI标准编排入口跳过 requestId={}, sessionId={}, reason={}, definitions={}",
                    context == null || context.request() == null ? null : context.request().getRequestId(),
                    context == null || context.session() == null ? null : context.session().getId(),
                    aiAgentOrchestrationService == null ? "no_orchestration_service" : "no_definitions",
                    definitions == null ? null : definitions.stream().map(AiToolDefinition::name).toList());
            return null;
        }
        try {
            return aiAgentOrchestrationService.run(context, definitions);
        } catch (RuntimeException error) {
            log.warn("AI标准编排失败，停止当前标准能力执行 requestId={}, sessionId={}",
                    context == null || context.request() == null ? null : context.request().getRequestId(),
                    context == null || context.session() == null ? null : context.session().getId(),
                    error);
            return null;
        }
    }

    private Map<String, Object> updateSemanticState(AiChatSession session,
                                                    AiChatDtos.Chat request,
                                                    Map<String, Object> nodeContext) {
        if (semanticStateService == null) {
            return Map.of();
        }
        try {
            semanticStateService.updateFromUser(session, request, nodeContext);
            Map<String, Object> inherited = semanticStateService.snapshotWithInheritedState(session);
            return inherited == null ? Map.of() : inherited;
        } catch (RuntimeException error) {
            log.warn("AI语义状态更新失败，继续使用无状态路由 requestId={}, sessionId={}",
                    request.getRequestId(), session.getId(), error);
            return Map.of();
        }
    }

    private Map<String, Object> snapshotSemanticState(AiChatSession session, boolean inherited) {
        if (semanticStateService == null) {
            return Map.of();
        }
        try {
            Map<String, Object> snapshot = inherited
                    ? semanticStateService.snapshotWithInheritedState(session)
                    : semanticStateService.snapshot(session);
            return snapshot == null ? Map.of() : snapshot;
        } catch (RuntimeException error) {
            log.warn("AI语义状态快照读取失败，继续使用无状态意图解析 sessionId={}",
                    session == null ? null : session.getId(), error);
            return Map.of();
        }
    }

    private Map<String, Object> enrichNodeContext(Map<String, Object> nodeContext,
                                                  Map<String, Object> semanticState) {
        if (semanticState == null || semanticState.isEmpty()) {
            return nodeContext == null ? Map.of() : nodeContext;
        }
        Map<String, Object> enriched = new LinkedHashMap<>(nodeContext == null ? Map.of() : nodeContext);
        enriched.put("semanticState", semanticState);
        return enriched;
    }

    private void completeNodeToolResult(AiChatSession session,
                                        AiChatDtos.Chat request,
                                        Map<String, Object> nodeContext,
                                        AiChatMessage assistantMessage,
                                        AiToolResult toolResult,
                                        SseEmitter emitter) throws IOException {
        assistantMessage.setContent(toolResult.text() == null ? "" : toolResult.text());
        if (toolResult.type() == AiToolResult.Type.COMMAND) {
            String commandType = stringValue(toolResult.payload() == null ? null : toolResult.payload().get("commandType"));
            Object commandPayload = toolResult.payload() == null ? null : toolResult.payload().get("commandPayload");
            if (commandType != null && !commandType.isBlank()) {
                assistantMessage.setCommandType(commandType);
                assistantMessage.setCommandPayload(objectMapper.writeValueAsString(commandPayload == null ? Map.of() : commandPayload));
                send(emitter, commandType, commandPayload == null ? Map.of() : commandPayload);
            }
        } else if (toolResult.type() == AiToolResult.Type.FORM_SUGGESTION) {
            assistantMessage.setCommandType("node_form_suggestion");
            assistantMessage.setCommandPayload(objectMapper.writeValueAsString(toolResult.payload()));
            send(emitter, "node_form_suggestion", toolResult.payload());
        }
        publishNodeToolDecision(session, request, nodeContext, toolResult);
        if (toolResult.type() != AiToolResult.Type.COMMAND) {
            sendToolTextIfPresent(emitter, toolResult);
        }
        complete(assistantMessage);
        completeStream(emitter);
    }

    private void publishNodeToolDecision(AiChatSession session,
                                         AiChatDtos.Chat request,
                                         Map<String, Object> nodeContext,
                                         AiToolResult toolResult) {
        if (semanticStateService == null
                || session == null
                || toolResult == null) {
            return;
        }
        Map<String, Object> patch = nodeDecisionPatch(session, nodeContext, toolResult);
        if (patch.isEmpty()) {
            return;
        }
        try {
            semanticStateService.publishNodeDecision(session, request, patch);
        } catch (RuntimeException error) {
            log.warn("节点级AI语义决定回写失败，忽略并继续响应 requestId={}, sessionId={}",
                    request == null ? null : request.getRequestId(), session.getId(), error);
        }
    }

    private Map<String, Object> nodeDecisionPatch(AiChatSession session,
                                                  Map<String, Object> nodeContext,
                                                  AiToolResult toolResult) {
        Map<String, Object> payload = toolResult.payload() == null ? Map.of() : toolResult.payload();
        List<Map<String, Object>> suggestions = compactSuggestions(payload.get("suggestions"));
        String nodeKey = firstText(session.getComponentKey(), firstText(
                nodeContext == null ? null : nodeContext.get("componentKey"),
                stringValue(nodeContext == null ? null : nodeContext.get("id"))
        ));
        if (nodeKey == null || nodeKey.isBlank()) {
            nodeKey = firstText(session.getComponentName(), "current");
        }
        Map<String, Object> patch = new LinkedHashMap<>();
        Map<String, Object> confirmed = confirmedFacts(payload, suggestions);
        if (!confirmed.isEmpty()) {
            patch.put("confirmed", confirmed);
        }
        if (!suggestions.isEmpty()) {
            Map<String, Object> nodeSummary = new LinkedHashMap<>();
            nodeSummary.put("componentKey", nodeKey);
            nodeSummary.put("componentType", firstText(session.getComponentType(),
                    stringValue(nodeContext == null ? null : nodeContext.get("componentType"))));
            nodeSummary.put("componentName", firstText(session.getComponentName(),
                    stringValue(nodeContext == null ? null : nodeContext.get("title"))));
            nodeSummary.put("resultType", toolResult.type().name());
            nodeSummary.put("explanation", boundedText(payload.get("explanation")));
            nodeSummary.put("targetPaths", suggestions.stream()
                    .map(item -> stringValue(item.get("targetPath")))
                    .filter(path -> path != null && !path.isBlank())
                    .distinct()
                    .toList());
            nodeSummary.put("suggestions", suggestions);
            patch.put("nodes", Map.of(nodeKey, nodeSummary));
        }
        return patch;
    }

    private Map<String, Object> confirmedFacts(Map<String, Object> payload,
                                               List<Map<String, Object>> suggestions) {
        List<Object> tables = new java.util.ArrayList<>();
        List<Object> fields = new java.util.ArrayList<>();
        addFacts(tables, payload.get("tables"), "tableName", "name");
        addFacts(fields, payload.get("fields"), "fieldName", "columnName", "name");
        Map<String, Object> confirmed = new LinkedHashMap<>();
        mergeRuntimeFacts(confirmed, payload.get("confirmedFacts"));
        mergeRuntimeFacts(confirmed, payload.get("confirmed_facts"));
        mergeRuntimeFacts(confirmed, payload.get("runtimeFacts"));
        mergeRuntimeFacts(confirmed, payload.get("runtime_facts"));
        if (!tables.isEmpty()) {
            confirmed.put("tables", tables);
        }
        if (!fields.isEmpty()) {
            confirmed.put("fields", fields);
        }
        return confirmed;
    }

    private void addFacts(List<Object> target, Object raw, String... preferredKeys) {
        if (!(raw instanceof Iterable<?> iterable)) {
            addFact(target, raw);
            return;
        }
        for (Object item : iterable) {
            if (item instanceof Map<?, ?> map) {
                Object value = null;
                for (String key : preferredKeys) {
                    value = map.get(key);
                    if (!isBlankValue(value)) {
                        break;
                    }
                }
                addFact(target, value);
            } else {
                addFact(target, item);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void mergeRuntimeFacts(Map<String, Object> confirmed, Object rawFacts) {
        if (!(rawFacts instanceof Map<?, ?> facts)) {
            return;
        }
        Map<String, Object> runtimeFacts = new LinkedHashMap<>();
        Object existing = confirmed.get("runtimeFacts");
        if (existing instanceof Map<?, ?> existingMap) {
            runtimeFacts.putAll((Map<String, Object>) existingMap);
        }
        for (Map.Entry<?, ?> entry : facts.entrySet()) {
            String key = entry.getKey() == null ? "" : String.valueOf(entry.getKey()).trim();
            Object value = boundedValue(entry.getValue());
            if (key.isBlank() || isBlankValue(value)) {
                continue;
            }
            runtimeFacts.put(key, value);
        }
        if (!runtimeFacts.isEmpty()) {
            confirmed.put("runtimeFacts", runtimeFacts);
        }
    }

    private void addFact(List<Object> target, Object value) {
        if (isBlankValue(value)) {
            return;
        }
        Object bounded = boundedValue(value);
        boolean exists = target.stream().anyMatch(item -> Objects.equals(String.valueOf(item), String.valueOf(bounded)));
        if (!exists) {
            target.add(bounded);
        }
    }

    private List<Map<String, Object>> compactSuggestions(Object rawSuggestions) {
        if (!(rawSuggestions instanceof Iterable<?> iterable)) {
            return List.of();
        }
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Object suggestion : iterable) {
            Map<String, Object> item = compactSuggestion(suggestion);
            if (!item.isEmpty()) {
                result.add(item);
            }
            if (result.size() >= MAX_PUBLISHED_SUGGESTIONS) {
                break;
            }
        }
        return result;
    }

    private Map<String, Object> compactSuggestion(Object suggestion) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (suggestion instanceof Map<?, ?> map) {
            putIfPresent(result, "title", boundedText(map.get("title")));
            putIfPresent(result, "targetPath", boundedText(map.get("targetPath")));
            putIfPresent(result, "value", boundedValue(map.get("value")));
            putIfPresent(result, "confidence", map.get("confidence"));
            return result;
        }
        try {
            Object title = suggestion.getClass().getMethod("getTitle").invoke(suggestion);
            Object targetPath = suggestion.getClass().getMethod("getTargetPath").invoke(suggestion);
            Object value = suggestion.getClass().getMethod("getValue").invoke(suggestion);
            Object confidence = suggestion.getClass().getMethod("getConfidence").invoke(suggestion);
            putIfPresent(result, "title", boundedText(title));
            putIfPresent(result, "targetPath", boundedText(targetPath));
            putIfPresent(result, "value", boundedValue(value));
            putIfPresent(result, "confidence", confidence);
            return result;
        } catch (ReflectiveOperationException ignored) {
            return Map.of();
        }
    }

    private Object boundedValue(Object value) {
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof String || value instanceof Character) {
            return boundedText(value);
        }
        if (value instanceof Iterable<?> iterable) {
            List<Object> values = new java.util.ArrayList<>();
            for (Object item : iterable) {
                values.add(boundedValue(item));
                if (values.size() >= MAX_PUBLISHED_SUGGESTIONS) {
                    break;
                }
            }
            return values;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> bounded = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                bounded.put(boundedText(entry.getKey()), boundedValue(entry.getValue()));
                if (bounded.size() >= MAX_PUBLISHED_SUGGESTIONS) {
                    break;
                }
            }
            return bounded;
        }
        return boundedText(value);
    }

    private String boundedText(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value).replaceAll("\\s+", " ").trim();
        if (text.length() <= MAX_PUBLISHED_TEXT_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_PUBLISHED_TEXT_LENGTH) + "...";
    }

    private void putIfPresent(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private boolean completeNodeClarificationIfPossible(AiChatSession session,
                                                        AiChatDtos.Chat request,
                                                        Map<String, Object> nodeContext,
                                                        AiChatMessage assistantMessage,
                                                        SseEmitter emitter) throws IOException {
        Map<String, Object> payload = nodeClarificationPayload(session, nodeContext);
        if (payload.isEmpty()) {
            return false;
        }
        String question = stringValue(payload.get("question"));
        assistantMessage.setContent(question);
        assistantMessage.setCommandType("ask_clarification");
        assistantMessage.setCommandPayload(objectMapper.writeValueAsString(payload));
        send(emitter, "ask_clarification", payload);
        complete(assistantMessage);
        completeStream(emitter);
        log.info("节点级AI未命中工具，已基于schema发起澄清 requestId={}, sessionId={}, field={}",
                request.getRequestId(), session.getId(), payload.get("fieldName"));
        return true;
    }

    private Map<String, Object> nodeClarificationPayload(AiChatSession session,
                                                         Map<String, Object> nodeContext) {
        Map<String, Object> missing = firstMissingRequiredProperty(nodeContext);
        if (missing.isEmpty()) {
            return Map.of();
        }
        String displayName = firstText(missing.get("displayName"), missing.get("fieldName"), missing.get("formJsonPath"));
        String path = stringValue(missing.get("formJsonPath"));
        String question = "当前节点还缺少必填配置：" + displayName + "。请补充这个值后我再继续。";
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("label", displayName);
        option.put("value", path == null || path.isBlank() ? stringValue(missing.get("fieldName")) : path);
        option.put("metadata", missing);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "ask_clarification");
        payload.put("question", question);
        payload.put("reason", "当前节点没有命中可安全执行的 AI 工具，且表单 schema 显示必填配置缺失。");
        payload.put("memoryType", "node_form_missing_required");
        payload.put("componentKey", session == null ? "" : session.getComponentKey());
        payload.put("componentType", session == null ? "" : firstText(session.getComponentType(), nodeContext.get("componentType")));
        payload.put("fieldName", missing.get("fieldName"));
        payload.put("targetPath", path);
        payload.put("options", List.of(option));
        return payload;
    }

    private Map<String, Object> firstMissingRequiredProperty(Map<String, Object> nodeContext) {
        Map<String, Object> form = asMap(nodeContext.get("form"));
        for (Map<String, Object> property : propertyPaths(nodeContext)) {
            if (!isRequiredProperty(property)) {
                continue;
            }
            String path = stringValue(property.get("formJsonPath"));
            String fieldName = stringValue(property.get("fieldName"));
            Object value = firstPresent(
                    path == null ? null : form.get(path),
                    fieldName == null ? null : form.get(fieldName),
                    valueAtSimplePath(form, path)
            );
            if (isBlankValue(value)) {
                return property;
            }
        }
        return Map.of();
    }

    private boolean isRequiredProperty(Map<String, Object> property) {
        Object required = property.get("required");
        return Boolean.TRUE.equals(required) || "true".equalsIgnoreCase(stringValue(required));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> propertyPaths(Map<String, Object> nodeContext) {
        Object raw = nodeContext.get("propertyPaths");
        if (!(raw instanceof Iterable<?>)) {
            Object schemaEnvelope = nodeContext.get("schema");
            if (schemaEnvelope instanceof Map<?, ?> map) {
                raw = ((Map<String, Object>) map).get("propertyPaths");
            }
        }
        if (!(raw instanceof Iterable<?> iterable)) {
            return List.of();
        }
        List<Map<String, Object>> properties = new java.util.ArrayList<>();
        for (Object item : iterable) {
            if (item instanceof Map<?, ?> map) {
                properties.add(new LinkedHashMap<>((Map<String, Object>) map));
            }
        }
        return properties;
    }

    private Object valueAtSimplePath(Map<String, Object> form, String path) {
        if (path == null || !path.startsWith("$.") || path.contains("[") || path.contains("*")) {
            return null;
        }
        Object current = form;
        for (String segment : path.substring(2).split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(segment);
        }
        return current;
    }

    private boolean isBlankValue(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof String text) {
            return text.isBlank();
        }
        if (value instanceof Iterable<?> iterable) {
            return !iterable.iterator().hasNext();
        }
        if (value instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return false;
    }

    private void completeNodeToolMiss(AiChatSession session,
                                      AiChatMessage assistantMessage,
                                      SseEmitter emitter) throws IOException {
        String text = "当前节点没有命中可安全执行的 AI 工具。请换一种更明确的说法，例如查询字段、生成 SQL、改写 SQL、修改表单字段或配置字段映射。";
        log.info("节点级AI未命中工具，已停止自由回答 sessionId={}, componentType={}",
                session.getId(), session.getComponentType());
        assistantMessage.setContent(text);
        sendTextIfPresent(emitter, text);
    }

    private void completeShellToolResult(AiChatSession session,
                                         AiChatMessage assistantMessage,
                                         AiToolResult toolResult,
                                         AiChatDtos.Chat request,
                                         SseEmitter emitter) throws IOException {
        assistantMessage.setContent(toolResult.text() == null ? "" : toolResult.text());
        if (toolResult.type() == AiToolResult.Type.COMMAND) {
            AiAssistantService.AiResponse response = responseFromToolResult(toolResult);
            if (response.text() != null && !response.text().isBlank()) {
                assistantMessage.setContent(response.text());
                sendResponseTextIfPresent(emitter, response);
            }
            if (response.promptVersions() != null) {
                assistantMessage.setPromptVersions(response.promptVersions());
            }
            handleResponse(session, assistantMessage, response, request, emitter);
            if ("flow_plan".equals(response.commandType()) && response.commandPayload() != null && canvasGenerationService != null) {
                AiAssistantService.AiResponse configRequirements =
                        inspectComponentConfiguration(request, response.commandPayload());
                if (configRequirements != null) {
                    handleResponse(session, assistantMessage, configRequirements, request, emitter);
                }
                AiAssistantService.AiResponse canvasResponse =
                        canvasGenerationService.generate(session, request, response.commandPayload());
                if (canvasResponse.text() != null && !canvasResponse.text().isEmpty()) {
                    assistantMessage.setContent(canvasResponse.text());
                    sendResponseTextIfPresent(emitter, canvasResponse);
                }
                if (canvasResponse.promptVersions() != null) {
                    assistantMessage.setPromptVersions(canvasResponse.promptVersions());
                }
                handleResponse(session, assistantMessage, canvasResponse, request, emitter);
            }
        } else {
            sendToolTextIfPresent(emitter, toolResult);
        }
        complete(assistantMessage);
        completeStream(emitter);
    }

    private void sendToolTextIfPresent(SseEmitter emitter, AiToolResult toolResult) throws IOException {
        if (toolResult == null || toolResult.text() == null || toolResult.text().isBlank()) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("content", toolResult.text());
        payload.put("readOnly", toolResult.readOnly());
        payload.put("applicable", toolResult.applicable());
        payload.put("applyMode", toolResult.payload() == null ? "" : toolResult.payload().getOrDefault("applyMode", ""));
        send(emitter, "text", payload);
    }

    @SuppressWarnings("unchecked")
    private AiAssistantService.AiResponse responseFromToolResult(AiToolResult toolResult) {
        Map<String, Object> payload = toolResult.payload() == null ? Map.of() : toolResult.payload();
        String commandType = stringValue(payload.get("commandType"));
        Object commandPayload = payload.get("commandPayload");
        return new AiAssistantService.AiResponse(
                toolResult.text(),
                commandType == null || commandType.isBlank() ? null : commandType,
                commandPayload instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of(),
                stringValue(payload.get("canvasXml")),
                stringValue(payload.get("promptVersions"))
        );
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private void complete(AiChatMessage message) {
        message.setStatus("completed");
        messageMapper.update(message, new LambdaUpdateWrapper<AiChatMessage>()
                .eq(AiChatMessage::getId, message.getId())
                .eq(AiChatMessage::getStatus, "streaming"));
    }

    private void fail(AiChatMessage message, Exception error) {
        message.setStatus("failed");
        message.setErrorMessage(safeMessage(error));
        messageMapper.update(message, new LambdaUpdateWrapper<AiChatMessage>()
                .eq(AiChatMessage::getId, message.getId())
                .eq(AiChatMessage::getStatus, "streaming"));
    }

    private void send(SseEmitter emitter, String type, Object payload) throws IOException {
        emitter.send(SseEmitter.event()
                .name(type)
                .data(Map.of("type", type, "payload", payload)));
    }

    private void completeStream(SseEmitter emitter) throws IOException {
        send(emitter, "done", Map.of());
        emitter.complete();
    }

    private void completeStreamQuietly(SseEmitter emitter) {
        try {
            completeStream(emitter);
        } catch (IOException ignored) {
            emitter.complete();
        }
    }

    private void sendTextIfPresent(SseEmitter emitter, String text) throws IOException {
        String safeText = sanitizeDisplayText(text);
        if (!safeText.isEmpty()) {
            int chunkSize = 160;
            for (int start = 0; start < safeText.length(); start += chunkSize) {
                int end = Math.min(start + chunkSize, safeText.length());
                send(emitter, "text", Map.of("content", safeText.substring(start, end)));
            }
        }
    }

    private void sendResponseTextIfPresent(SseEmitter emitter, AiAssistantService.AiResponse response) throws IOException {
        if (response == null || response.text() == null || response.text().isBlank()) {
            return;
        }
        if (response.commandType() != null && !"design_advice".equals(response.commandType())) {
            return;
        }
        sendTextIfPresent(emitter, response.text());
    }

    private String sanitizeDisplayText(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("{")
                || trimmed.startsWith("[")
                || trimmed.startsWith("<")
                || trimmed.startsWith("```")) {
            return "";
        }
        return text;
    }

    private boolean completePreflightIfNeeded(AiChatSession session,
                                              AiChatDtos.Chat request,
                                              Map<String, Object> context,
                                              AiChatMessage assistantMessage,
                                              SseEmitter emitter,
                                              boolean nodeScoped) throws IOException {
        AiPreflightClassifier.Decision decision = preflightDecision(request, context, nodeScoped);
        if (decision.action() == AiPreflightClassifier.Action.ACT) {
            return false;
        }
        Map<String, Object> payload = preflightPayload(request, context, nodeScoped, decision);
        String question = stringValue(payload.get("question"));
        assistantMessage.setContent(question);
        assistantMessage.setCommandType("ask_clarification");
        assistantMessage.setCommandPayload(objectMapper.writeValueAsString(payload));
        send(emitter, "ask_clarification", payload);
        complete(assistantMessage);
        completeStream(emitter);
        log.info("AI Preflight 请求{} requestId={}, sessionId={}, scope={}, reason={}",
                decision.action() == AiPreflightClassifier.Action.CLARIFY ? "澄清" : "确认",
                request.getRequestId(), session == null ? null : session.getId(), nodeScoped ? "node" : "global",
                decision.reason());
        return true;
    }

    private boolean sendPreflightIfNeeded(AiChatDtos.Chat request,
                                          SseEmitter emitter,
                                          boolean nodeScoped,
                                          Map<String, Object> context) throws IOException {
        AiPreflightClassifier.Decision decision = preflightDecision(request, context, nodeScoped);
        if (decision.action() == AiPreflightClassifier.Action.ACT) {
            return false;
        }
        Map<String, Object> payload = preflightPayload(request, context, nodeScoped, decision);
        send(emitter, "ask_clarification", payload);
        completeStream(emitter);
        log.info("AI Preflight 请求{} requestId={}, scope={}, reason={}",
                decision.action() == AiPreflightClassifier.Action.CLARIFY ? "澄清" : "确认",
                request == null ? null : request.getRequestId(), nodeScoped ? "node" : "global", decision.reason());
        return true;
    }

    private boolean completePreflightCancellationIfNeeded(AiChatDtos.Chat request,
                                                          AiChatMessage assistantMessage,
                                                          SseEmitter emitter) throws IOException {
        if (!isPreflightCancelled(request)) {
            return false;
        }
        String text = "已取消执行。你可以补充目标后再让我继续。";
        assistantMessage.setContent(text);
        sendTextIfPresent(emitter, text);
        complete(assistantMessage);
        completeStream(emitter);
        return true;
    }

    private boolean sendPreflightCancellationIfNeeded(AiChatDtos.Chat request,
                                                      SseEmitter emitter) throws IOException {
        if (!isPreflightCancelled(request)) {
            return false;
        }
        sendTextIfPresent(emitter, "已取消执行。你可以补充目标后再让我继续。");
        completeStream(emitter);
        return true;
    }

    private AiPreflightClassifier.Decision preflightDecision(AiChatDtos.Chat request,
                                                             Map<String, Object> context,
                                                             boolean nodeScoped) {
        if (request == null
                || isSystemAction(request)
                || isPreflightConfirmed(request)
                || isStructuredClarificationAnswer(request)) {
            return AiPreflightClassifier.Decision.act("", "", "");
        }
        String message = request.getMessage() == null ? "" : request.getMessage().trim();
        if (message.isBlank()) {
            return AiPreflightClassifier.Decision.act("", "", "");
        }
        if (preflightClassifier != null) {
            AiPreflightClassifier.Decision decision = preflightClassifier.classify(message, nodeScoped, context);
            if (decision != null) {
                return decision;
            }
        }
        return fallbackPreflightDecision(message, nodeScoped);
    }

    private AiPreflightClassifier.Decision fallbackPreflightDecision(String message, boolean nodeScoped) {
        return AiPreflightClassifier.Decision.confirm(preflightSummary(message, Map.of(), nodeScoped), "执行前确认范围");
    }

    private Map<String, Object> preflightPayload(AiChatDtos.Chat request,
                                                 Map<String, Object> context,
                                                 boolean nodeScoped,
                                                 AiPreflightClassifier.Decision decision) {
        String originalMessage = request == null ? "" : Objects.toString(request.getMessage(), "");
        String scope = nodeScoped ? "当前节点" : "全局流程";
        String summary = firstText(
                decision == null ? null : decision.summary(),
                preflightSummary(originalMessage, context, nodeScoped)
        );

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "ask_clarification");
        payload.put("question", preflightQuestion(summary, decision));
        payload.put("reason", firstText(
                decision == null ? null : decision.reason(),
                "执行前先确认目标和范围，避免未对齐时直接消耗大量工具调用。"
        ));
        payload.put("memoryType", PREFLIGHT_MEMORY_TYPE);
        payload.put("questionId", request == null ? "" : request.getRequestId() + ":preflight");
        payload.put("scope", scope);
        payload.put("summary", summary);
        payload.put("decision", decision == null ? "confirm" : decision.action().name().toLowerCase(java.util.Locale.ROOT));
        payload.put("options", preflightOptions(originalMessage, summary, nodeScoped, decision));
        return payload;
    }

    private String preflightQuestion(String summary, AiPreflightClassifier.Decision decision) {
        if (decision != null && decision.action() == AiPreflightClassifier.Action.CLARIFY) {
            return firstText(decision.question(), "请先补充目标、输入输出或影响范围。");
        }
        return "我将先确认目标：" + summary + "。确认后再调用工具执行，是否继续？";
    }

    private List<Map<String, Object>> preflightOptions(String originalMessage,
                                                       String summary,
                                                       boolean nodeScoped,
                                                       AiPreflightClassifier.Decision decision) {
        if (decision != null && decision.action() == AiPreflightClassifier.Action.CLARIFY) {
            return List.of();
        }
        Map<String, Object> continueOption = new LinkedHashMap<>();
        continueOption.put("label", "继续");
        continueOption.put("value", "continue");
        continueOption.put("metadata", Map.of(
                "originalMessage", originalMessage,
                "summary", summary,
                "nodeScoped", nodeScoped
        ));
        Map<String, Object> cancelOption = new LinkedHashMap<>();
        cancelOption.put("label", "先不执行");
        cancelOption.put("value", "cancel");
        cancelOption.put("metadata", Map.of(
                "originalMessage", originalMessage,
                "summary", summary,
                "nodeScoped", nodeScoped
        ));
        return List.of(continueOption, cancelOption);
    }

    private String preflightSummary(String message, Map<String, Object> context, boolean nodeScoped) {
        String target = boundedText(message);
        if (!nodeScoped) {
            return "围绕全局目标「" + target + "」澄清目的、输入输出和影响范围";
        }
        String componentName = firstText(
                context == null ? null : context.get("title"),
                context == null ? null : context.get("componentName"),
                context == null ? null : context.get("componentType"),
                "当前节点"
        );
        return "围绕「" + boundedText(componentName) + "」处理「" + target + "」";
    }

    private boolean isPreflightConfirmed(AiChatDtos.Chat request) {
        AiChatDtos.ClarificationAnswer answer = request == null ? null : request.getClarificationAnswer();
        return answer != null
                && PREFLIGHT_MEMORY_TYPE.equals(answer.getMemoryType())
                && "continue".equalsIgnoreCase(Objects.toString(answer.getSelectedValue(), ""));
    }

    private boolean isPreflightCancelled(AiChatDtos.Chat request) {
        AiChatDtos.ClarificationAnswer answer = request == null ? null : request.getClarificationAnswer();
        return answer != null
                && PREFLIGHT_MEMORY_TYPE.equals(answer.getMemoryType())
                && "cancel".equalsIgnoreCase(Objects.toString(answer.getSelectedValue(), ""));
    }

    private boolean isStructuredClarificationAnswer(AiChatDtos.Chat request) {
        AiChatDtos.ClarificationAnswer answer = request == null ? null : request.getClarificationAnswer();
        if (answer == null || PREFLIGHT_MEMORY_TYPE.equals(answer.getMemoryType())) {
            return false;
        }
        Map<String, Object> metadata = answer.getMetadata();
        if (metadata != null && !metadata.isEmpty()) {
            return true;
        }
        String selectedValue = Objects.toString(answer.getSelectedValue(), "").trim();
        return !selectedValue.isBlank();
    }

    private void applyPreflightAnswer(AiChatDtos.Chat request) {
        if (!isPreflightConfirmed(request)) {
            return;
        }
        Map<String, Object> metadata = request.getClarificationAnswer().getMetadata();
        String originalMessage = metadata == null ? "" : Objects.toString(metadata.get("originalMessage"), "");
        if (!originalMessage.isBlank()) {
            request.setMessage(originalMessage);
        }
    }

    private void applyClarificationAnswer(AiChatDtos.Chat request) {
        if (request != null
                && request.getClarificationAnswer() != null
                && PREFLIGHT_MEMORY_TYPE.equals(request.getClarificationAnswer().getMemoryType())) {
            return;
        }
        if (businessModelService != null && request.getClarificationAnswer() != null) {
            businessModelService.applyClarificationAnswer(request);
        }
    }

    private boolean isSystemAction(AiChatDtos.Chat request) {
        return request != null && Boolean.TRUE.equals(request.getSystemAction());
    }

    private AiEtlOrchestratorService.OrchestrationResult prepareEtlOrchestration(AiChatSession session,
                                                                                 AiChatDtos.Chat request) {
        if (etlOrchestratorService != null) {
            return etlOrchestratorService.prepare(session, request);
        }
        return null;
    }

    private void sendStageProgress(SseEmitter emitter,
                                   AiChatSession session,
                                   AiEtlOrchestratorService.OrchestrationResult orchestration) throws IOException {
        if (orchestration == null) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sessionId", session.getId());
        payload.put("shellId", session.getShellId());
        payload.put("stage", orchestration.stage().name());
        payload.put("context", orchestration.context());
        send(emitter, "stage_progress", payload);
    }

    private AiAssistantService.AiResponse inspectComponentConfiguration(AiChatDtos.Chat request,
                                                                       Map<String, Object> flowPlan) {
        if (componentConfigurationRequirementService == null) {
            return null;
        }
        return componentConfigurationRequirementService.inspect(request, flowPlan);
    }

    private Map<String, Object> flowPlanFromContext(AiChatDtos.Chat request) {
        if (request.getOrchestrationContext() == null) {
            return null;
        }
        Object raw = request.getOrchestrationContext().get("flowPlan");
        if (!(raw instanceof Map<?, ?> source) || source.isEmpty()) {
            return null;
        }
        Map<String, Object> flowPlan = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            if (key != null) {
                flowPlan.put(Objects.toString(key), value);
            }
        });
        return flowPlan.isEmpty() ? null : flowPlan;
    }

    private String safeMessage(Exception error) {
        return error.getMessage() == null ? "AI 请求处理失败" : error.getMessage();
    }

    private Map<String, Object> nodeContext(AiChatDtos.Chat request) {
        if (request.getOrchestrationContext() == null) {
            return Map.of();
        }
        return asMap(request.getOrchestrationContext().get("nodeChatContext"));
    }

    private Map<String, Object> shellContext(AiChatSession session, AiChatDtos.Chat request) {
        Map<String, Object> context = new LinkedHashMap<>();
        if (request != null && request.getOrchestrationContext() != null) {
            context.putAll(request.getOrchestrationContext());
        }
        if (request != null
                && request.getCanvasSnapshot() != null
                && !request.getCanvasSnapshot().isBlank()
                && canvasSnapshotService != null) {
            try {
                context.put("canvasGraph", canvasSnapshotService.toGraph(request.getCanvasSnapshot()));
            } catch (RuntimeException error) {
                log.warn("画布结构化索引生成失败，继续使用原始上下文 requestId={}",
                        request.getRequestId(), error);
            }
        }
        context.put("shellCategory", session == null ? null : session.getShellCategory());
        return context;
    }

    private Map<String, Object> currentCanvasGraph(AiChatDtos.Chat request) {
        if (request == null
                || request.getCanvasSnapshot() == null
                || request.getCanvasSnapshot().isBlank()
                || canvasSnapshotService == null) {
            return Map.of();
        }
        try {
            return canvasSnapshotService.toGraph(request.getCanvasSnapshot());
        } catch (RuntimeException error) {
            log.warn("画布补丁图结构校验索引生成失败，退回基础补丁校验 requestId={}",
                    request.getRequestId(), error);
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> rawMap) {
            return (Map<String, Object>) rawMap;
        }
        return Map.of();
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = textValue(value);
            if (text != null && !text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private String textValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private double doubleValue(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
                return 0.0;
            }
        }
        return 0.0;
    }

    private boolean shouldUseCanvasPatch(AiChatDtos.Chat request) {
        if (intentResolveService != null && capabilityRegistry != null) {
            return false;
        }
        if (AiScopeResolver.isNodeScoped(request)
                || request.getCanvasSnapshot() == null || request.getCanvasSnapshot().isBlank()
                || request.getMessage() == null) {
            return false;
        }
        Map<String, Object> intent = classifyConversationIntent(request, null, true);
        return "canvas_patch".equals(textValue(intent.get("action")))
                && doubleValue(intent.get("confidence")) >= 0.75;
    }

    private boolean shouldPlanFlow(AiChatDtos.Chat request) {
        // 无画布全局 AI 入口（chatWithoutCanvas）未接入新编排链路（tryShellCapability），
        // 仍依赖 AiConversationIntentClassifier 判定 plan_flow 意图后走 flowPlanningService.plan()。
        // 注意：不要因 intentResolveService/capabilityRegistry 存在就短路返回 false，
        // 那会让无画布场景的流程创建能力消失（回归）。
        if (request.getMessage() == null || request.getMessage().isBlank()) {
            return false;
        }
        Map<String, Object> intent = classifyConversationIntent(request, null, false);
        return "plan_flow".equals(textValue(intent.get("action")))
                && doubleValue(intent.get("confidence")) >= 0.75;
    }

    private Map<String, Object> classifyConversationIntent(AiChatDtos.Chat request,
                                                           String shellCategory,
                                                           boolean hasCanvas) {
        if (conversationIntentClassifier == null) {
            return Map.of("action", "unknown", "confidence", 0.0);
        }
        return conversationIntentClassifier.classify(request, shellCategory, hasCanvas);
    }
}
