package com.nxin.framework.service.ai.semantic;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.entity.ai.AiSemanticState;
import com.nxin.framework.entity.ai.AiSemanticStateEvent;
import com.nxin.framework.mapper.ai.AiChatSessionMapper;
import com.nxin.framework.mapper.ai.AiSemanticStateEventMapper;
import com.nxin.framework.mapper.ai.AiSemanticStateMapper;
import com.nxin.framework.service.ai.AiModelClient;
import com.nxin.framework.service.ai.AiScopeResolver;
import com.nxin.framework.service.ai.PromptFragments;
import com.nxin.framework.service.ai.orchestration.FlowRepairExecutionResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
public class AiSemanticStateService {
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    @Autowired
    private AiSemanticStateMapper stateMapper;
    @Autowired
    private AiSemanticStateEventMapper eventMapper;
    @Autowired
    private AiChatSessionMapper sessionMapper;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public Map<String, Object> updateFromUser(AiChatSession session,
                                              AiChatDtos.Chat request,
                                              Map<String, Object> nodeContext) {
        AiSemanticState state = loadOrCreate(session);
        Map<String, Object> before = parseState(state.getStateJson());
        Map<String, Object> patch = extractPatch(session, request, nodeContext, before);
        if (patch.isEmpty()) {
            recordEvent(session, state, request, "user", before, patch, before, "empty", null);
            return before;
        }
        Map<String, Object> after = mergeState(before, patch, request);
        state.setStateJson(toJson(after));
        state.setModifyTime(LocalDateTime.now());
        stateMapper.updateById(state);
        recordEvent(session, state, request, "user", before, patch, after, "completed", null);
        log.info("AI语义状态已更新 requestId={}, sessionId={}, stateId={}, patch={}",
                request.getRequestId(), session.getId(), state.getId(), abbreviate(toJson(patch), 1000));
        return after;
    }

    @Transactional
    public Map<String, Object> applyToolFeedback(AiChatSession session,
                                                 AiChatDtos.Chat request,
                                                 Map<String, Object> patch) {
        AiSemanticState state = loadOrCreate(session);
        Map<String, Object> before = parseState(state.getStateJson());
        Map<String, Object> after = mergeState(before, patch == null ? Map.of() : patch, request);
        state.setStateJson(toJson(after));
        state.setModifyTime(LocalDateTime.now());
        stateMapper.updateById(state);
        recordEvent(session, state, request, "tool", before, patch == null ? Map.of() : patch, after, "completed", null);
        return after;
    }

    @Transactional
    public Map<String, Object> applyResolvedIntent(AiChatSession session,
                                                   AiChatDtos.Chat request,
                                                   Map<String, Object> semanticPatch,
                                                   Map<String, Object> operationMemoryPatch) {
        AiSemanticState state = loadOrCreate(session);
        Map<String, Object> before = parseState(state.getStateJson());
        Map<String, Object> patch = resolvedIntentPatch(semanticPatch, operationMemoryPatch);
        Map<String, Object> after = mergeState(before, patch, request);
        state.setStateJson(toJson(after));
        state.setModifyTime(LocalDateTime.now());
        stateMapper.updateById(state);
        recordEvent(session, state, request, "intent_resolve", before, patch, after, "completed", null);
        return after;
    }

    @Transactional
    public Map<String, Object> applyRepairResults(AiChatSession session,
                                                  AiChatDtos.Chat request,
                                                  List<FlowRepairExecutionResult> repairResults) {
        Map<String, Object> patch = repairResultsPatch(repairResults);
        if (patch.isEmpty()) {
            return snapshot(session);
        }
        AiSemanticState state = loadOrCreate(session);
        Map<String, Object> before = parseState(state.getStateJson());
        Map<String, Object> after = mergeState(before, patch, request);
        state.setStateJson(toJson(after));
        state.setModifyTime(LocalDateTime.now());
        stateMapper.updateById(state);
        recordEvent(session, state, request, "flow_repair", before, patch, after, "completed", null);
        return after;
    }

    public Map<String, Object> snapshot(AiChatSession session) {
        AiSemanticState state = findState(session);
        if (state == null) {
            return defaultState(session);
        }
        return parseState(state.getStateJson());
    }

    public Map<String, Object> snapshotWithInheritedState(AiChatSession session) {
        Map<String, Object> local = snapshot(session);
        if (!AiScopeResolver.isNodeSession(session)) {
            return local;
        }
        AiChatSession shellSession = findShellSession(session);
        if (shellSession == null) {
            return local;
        }
        return mergeInheritedState(snapshot(shellSession), local);
    }

    @Transactional
    public Map<String, Object> publishNodeDecision(AiChatSession nodeSession,
                                                   AiChatDtos.Chat request,
                                                   Map<String, Object> patch) {
        if (!AiScopeResolver.isNodeSession(nodeSession) || patch == null || patch.isEmpty()) {
            return Map.of();
        }
        AiChatSession shellSession = findShellSession(nodeSession);
        if (shellSession == null) {
            return Map.of();
        }
        AiSemanticState state = loadOrCreate(shellSession);
        Map<String, Object> before = parseState(state.getStateJson());
        Map<String, Object> after = mergeState(before, patch, request);
        state.setStateJson(toJson(after));
        state.setModifyTime(LocalDateTime.now());
        stateMapper.updateById(state);
        recordEvent(shellSession, state, request, "node_tool", before, patch, after, "completed", null);
        return after;
    }

    @Transactional
    public Map<String, Object> publishNodeFormSaved(AiChatSession nodeSession,
                                                    AiChatDtos.Chat request,
                                                    Map<String, Object> finalForm) {
        if (!AiScopeResolver.isNodeSession(nodeSession) || finalForm == null || finalForm.isEmpty()) {
            return Map.of();
        }
        AiChatSession shellSession = findShellSession(nodeSession);
        if (shellSession == null) {
            return Map.of();
        }
        String nodeKey = componentKey(nodeSession);
        Map<String, Object> formSnapshot = new LinkedHashMap<>(finalForm);
        Map<String, Object> nodeSummary = new LinkedHashMap<>();
        nodeSummary.put("componentKey", nodeKey);
        nodeSummary.put("componentType", nullSafe(nodeSession.getComponentType()));
        nodeSummary.put("componentName", nullSafe(nodeSession.getComponentName()));
        nodeSummary.put("commitType", "form_saved");
        nodeSummary.put("form", formSnapshot);

        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("confirmed", Map.of("formValues", Map.of(nodeKey, formSnapshot)));
        patch.put("nodes", Map.of(nodeKey, nodeSummary));

        AiSemanticState state = loadOrCreate(shellSession);
        Map<String, Object> before = parseState(state.getStateJson());
        Map<String, Object> after = mergeState(before, patch, request);
        state.setStateJson(toJson(after));
        state.setModifyTime(LocalDateTime.now());
        stateMapper.updateById(state);
        recordEvent(shellSession, state, request, "node_form_saved", before, patch, after, "completed", null);
        return after;
    }

    private AiSemanticState loadOrCreate(AiChatSession session) {
        AiSemanticState existing = findState(session);
        if (existing != null) {
            return existing;
        }
        AiSemanticState created = new AiSemanticState();
        created.setSessionId(session.getId());
        created.setScope(scope(session));
        created.setComponentKey(componentKey(session));
        created.setComponentType(session.getComponentType());
        created.setStateJson(toJson(defaultState(session)));
        created.setStatus("active");
        created.setCreateTime(LocalDateTime.now());
        created.setModifyTime(LocalDateTime.now());
        created.setVersion(1);
        stateMapper.insert(created);
        return created;
    }

    private AiSemanticState findState(AiChatSession session) {
        return stateMapper.selectOne(new LambdaQueryWrapper<AiSemanticState>()
                .eq(AiSemanticState::getSessionId, session.getId())
                .eq(AiSemanticState::getScope, scope(session))
                .eq(AiSemanticState::getComponentKey, componentKey(session)));
    }

    private Map<String, Object> extractPatch(AiChatSession session,
                                             AiChatDtos.Chat request,
                                             Map<String, Object> nodeContext,
                                             Map<String, Object> currentState) {
        String response = modelClient.complete(buildPatchPrompt(session, request, nodeContext, currentState), request.getMessage());
        Map<String, Object> parsed = extractJson(response);
        if (parsed.isEmpty()) {
            log.warn("AI语义状态提取失败 requestId={}, response={}", request.getRequestId(), abbreviate(response, 1000));
        }
        return parsed;
    }

    private String buildPatchPrompt(AiChatSession session,
                                    AiChatDtos.Chat request,
                                    Map<String, Object> nodeContext,
                                    Map<String, Object> currentState) {
        return """
                你是 intent.update_context。你的唯一任务是把用户本轮自然语言转换为“会话语义状态 patch”，不要回答用户，不要选择业务 Tool。
                """ + PromptFragments.JSON_ONLY + """

                ## 状态含义
                confirmed：用户明确确认或工具已经验证的信息。
                candidates：可能相关但尚未确认的信息。
                missing：继续完成任务还缺少的信息。
                rejected：用户明确否定、纠正或工具证明不可用的信息。
                intent：本轮用户希望系统下一步做什么，可给出 actionHint，但不要执行。

                ## 合并优先级
                用户本轮显式纠正 > 当前节点状态 > 工具事实 > 流程规划建议 > 向量召回候选 > 模型推测。
                如果用户说“不是/不要/改成/明确是/就用/应该从这里”，要把被否定的信息放入 rejected，把新确认信息放入 confirmed。

                {
                  "confirmed": {
                    "tables": [],
                    "fields": [],
                    "datasourceIds": [],
                    "formValues": {}
                  },
                  "candidates": {
                    "tables": [],
                    "fields": [],
                    "businessTerms": []
                  },
                  "missing": [],
                  "rejected": {
                    "tables": [],
                    "fields": [],
                    "assumptions": []
                  },
                  "intent": {
                    "actionHint": "metadata.find_table | metadata.list_fields | sql.generate_sql | pdi.render_intent | form.suggest_patch | flow.create_draft | none",
                    "confidence": 0.0,
                    "reason": ""
                  },
                  "notes": []
                }

                ## 会话
                %s

                ## 当前语义状态
                %s

                ## 当前节点上下文
                %s
                """.formatted(
                toJson(Map.of(
                        "sessionId", session.getId(),
                        "scope", scope(session),
                        "componentKey", componentKey(session),
                        "componentType", nullSafe(session.getComponentType()),
                        "requestId", request.getRequestId()
                )),
                toJson(currentState),
                toJson(nodeContext == null ? Map.of() : nodeContext)
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mergeState(Map<String, Object> before,
                                           Map<String, Object> patch,
                                           AiChatDtos.Chat request) {
        Map<String, Object> after = new LinkedHashMap<>(defaultState(null));
        after.putAll(before == null ? Map.of() : before);
        mergeSection(after, patch, "confirmed");
        mergeSection(after, patch, "candidates");
        mergeSection(after, patch, "rejected");
        mergeSection(after, patch, "nodes");
        mergeSection(after, patch, "operations");
        mergeList(after, patch, "missing");
        mergeList(after, patch, "notes");
        if (patch.get("intent") instanceof Map<?, ?> intentPatch) {
            after.put("intent", new LinkedHashMap<>((Map<String, Object>) intentPatch));
        }
        applyCorrectionPriority(after);
        after.put("lastRequestId", request == null ? null : request.getRequestId());
        after.put("lastUserMessage", request == null ? null : request.getMessage());
        after.put("updatedAt", LocalDateTime.now().toString());
        return after;
    }

    @SuppressWarnings("unchecked")
    private void mergeSection(Map<String, Object> state, Map<String, Object> patch, String key) {
        Object rawPatch = patch == null ? null : patch.get(key);
        if (!(rawPatch instanceof Map<?, ?> patchMap)) {
            return;
        }
        Map<String, Object> target = section(state, key);
        for (Map.Entry<?, ?> entry : patchMap.entrySet()) {
            String field = String.valueOf(entry.getKey());
            Object value = entry.getValue();
            if (value instanceof List<?> list) {
                target.put(field, unionList(asList(target.get(field)), list));
            } else if (value instanceof Map<?, ?> map) {
                Map<String, Object> merged = new LinkedHashMap<>();
                Object existing = target.get(field);
                if (existing instanceof Map<?, ?> existingMap) {
                    merged.putAll((Map<String, Object>) existingMap);
                }
                merged.putAll((Map<String, Object>) map);
                target.put(field, merged);
            } else if (value != null) {
                target.put(field, value);
            }
        }
    }

    private void mergeList(Map<String, Object> state, Map<String, Object> patch, String key) {
        Object value = patch == null ? null : patch.get(key);
        if (value instanceof List<?> list) {
            state.put(key, unionList(asList(state.get(key)), list));
        }
    }

    private void applyCorrectionPriority(Map<String, Object> state) {
        Map<String, Object> confirmed = section(state, "confirmed");
        Map<String, Object> candidates = section(state, "candidates");
        Map<String, Object> rejected = section(state, "rejected");
        removeAll(confirmed, "tables", asList(rejected.get("tables")));
        removeAll(candidates, "tables", asList(rejected.get("tables")));
        removeAll(confirmed, "fields", asList(rejected.get("fields")));
        removeAll(candidates, "fields", asList(rejected.get("fields")));
        removeAll(rejected, "tables", asList(confirmed.get("tables")));
        removeAll(rejected, "fields", asList(confirmed.get("fields")));
        removeConfirmedRuntimeFacts(candidates, confirmed);
        removeRejectedRuntimeFacts(confirmed, rejected);
        removeRejectedRuntimeFacts(candidates, rejected);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> section(Map<String, Object> state, String key) {
        Object raw = state.get(key);
        if (raw instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        Map<String, Object> created = new LinkedHashMap<>();
        state.put(key, created);
        return created;
    }

    private void removeAll(Map<String, Object> section, String key, List<?> values) {
        if (values.isEmpty()) {
            return;
        }
        List<Object> kept = asList(section.get(key)).stream()
                .filter(item -> values.stream().noneMatch(value -> sameToken(item, value)))
                .toList();
        section.put(key, kept);
    }

    @SuppressWarnings("unchecked")
    private void removeRejectedRuntimeFacts(Map<String, Object> section, Map<String, Object> rejected) {
        Object rawFacts = section.get("runtimeFacts");
        Object rawRejected = rejected.get("runtimeFacts");
        if (!(rawFacts instanceof Map<?, ?> facts) || !(rawRejected instanceof Map<?, ?> rejectedFacts)) {
            return;
        }
        Map<String, Object> kept = new LinkedHashMap<>((Map<String, Object>) facts);
        for (Map.Entry<?, ?> entry : rejectedFacts.entrySet()) {
            String key = entry.getKey() == null ? "" : String.valueOf(entry.getKey());
            if (key.isBlank() || !kept.containsKey(key)) {
                continue;
            }
            Object rejectedValue = entry.getValue();
            if (sameToken(kept.get(key), rejectedValue)) {
                kept.remove(key);
            }
        }
        section.put("runtimeFacts", kept);
    }

    @SuppressWarnings("unchecked")
    private void removeConfirmedRuntimeFacts(Map<String, Object> section, Map<String, Object> confirmed) {
        Object rawFacts = section.get("runtimeFacts");
        Object rawConfirmed = confirmed.get("runtimeFacts");
        if (!(rawFacts instanceof Map<?, ?> facts) || !(rawConfirmed instanceof Map<?, ?> confirmedFacts)) {
            return;
        }
        Map<String, Object> kept = new LinkedHashMap<>((Map<String, Object>) facts);
        for (Object rawKey : confirmedFacts.keySet()) {
            String key = rawKey == null ? "" : String.valueOf(rawKey);
            if (!key.isBlank()) {
                kept.remove(key);
            }
        }
        section.put("runtimeFacts", kept);
    }

    private List<Object> unionList(List<?> current, List<?> additions) {
        List<Object> merged = new ArrayList<>();
        for (Object item : current) {
            addDistinct(merged, item);
        }
        for (Object item : additions) {
            addDistinct(merged, item);
        }
        return merged;
    }

    private void addDistinct(List<Object> list, Object item) {
        if (item == null || String.valueOf(item).isBlank()) {
            return;
        }
        boolean exists = list.stream().anyMatch(existing -> sameToken(existing, item));
        if (!exists) {
            list.add(item);
        }
    }

    private boolean sameToken(Object left, Object right) {
        return normalizeToken(left).equals(normalizeToken(right));
    }

    private String normalizeToken(Object value) {
        return value == null ? "" : String.valueOf(value).trim().toLowerCase(java.util.Locale.ROOT);
    }

    private List<Object> asList(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return List.of();
    }

    private Map<String, Object> defaultState(AiChatSession session) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("scope", session == null ? "" : scope(session));
        state.put("componentKey", session == null ? "" : componentKey(session));
        state.put("componentType", session == null ? "" : nullSafe(session.getComponentType()));
        state.put("confirmed", new LinkedHashMap<>(Map.of(
                "tables", List.of(),
                "fields", List.of(),
                "datasourceIds", List.of(),
                "runtimeFacts", Map.of(),
                "formValues", Map.of()
        )));
        state.put("candidates", new LinkedHashMap<>(Map.of(
                "tables", List.of(),
                "fields", List.of(),
                "runtimeFacts", Map.of(),
                "businessTerms", List.of()
        )));
        state.put("missing", List.of());
        state.put("rejected", new LinkedHashMap<>(Map.of(
                "tables", List.of(),
                "fields", List.of(),
                "runtimeFacts", Map.of(),
                "assumptions", List.of()
        )));
        state.put("nodes", new LinkedHashMap<>());
        state.put("operations", new LinkedHashMap<>());
        state.put("intent", new LinkedHashMap<>(Map.of(
                "actionHint", "none",
                "confidence", 0.0,
                "reason", ""
        )));
        state.put("notes", List.of());
        return state;
    }

    private Map<String, Object> resolvedIntentPatch(Map<String, Object> semanticPatch,
                                                    Map<String, Object> operationMemoryPatch) {
        Map<String, Object> patch = new LinkedHashMap<>(semanticPatch == null ? Map.of() : semanticPatch);
        if (operationMemoryPatch == null || operationMemoryPatch.isEmpty()) {
            return patch;
        }
        Map<String, Object> operations = new LinkedHashMap<>();
        Object existing = patch.get("operations");
        if (existing instanceof Map<?, ?> existingMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> typed = (Map<String, Object>) existingMap;
            operations.putAll(typed);
        }
        Object wrapped = operationMemoryPatch.get("operations");
        if (wrapped instanceof Map<?, ?> wrappedMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> typed = (Map<String, Object>) wrappedMap;
            operations.putAll(typed);
        } else {
            operations.putAll(operationMemoryPatch);
        }
        patch.put("operations", operations);
        return patch;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> repairResultsPatch(List<FlowRepairExecutionResult> repairResults) {
        Map<String, Object> patch = new LinkedHashMap<>();
        for (FlowRepairExecutionResult result : repairResults == null ? List.<FlowRepairExecutionResult>of() : repairResults) {
            if (result == null || result.statePatch().isEmpty()) {
                continue;
            }
            mergeSection(patch, result.statePatch(), "confirmed");
            mergeSection(patch, result.statePatch(), "candidates");
            mergeSection(patch, result.statePatch(), "rejected");
            mergeSection(patch, result.statePatch(), "nodes");
            mergeSection(patch, result.statePatch(), "operations");
            mergeList(patch, result.statePatch(), "missing");
            mergeList(patch, result.statePatch(), "notes");
            if (result.statePatch().get("intent") instanceof Map<?, ?> intentPatch) {
                patch.put("intent", new LinkedHashMap<>((Map<String, Object>) intentPatch));
            }
        }
        return patch;
    }

    private void recordEvent(AiChatSession session,
                             AiSemanticState state,
                             AiChatDtos.Chat request,
                             String source,
                             Map<String, Object> before,
                             Map<String, Object> patch,
                             Map<String, Object> after,
                             String status,
                             String errorMessage) {
        AiSemanticStateEvent event = new AiSemanticStateEvent();
        event.setSessionId(session.getId());
        event.setStateId(state.getId());
        event.setRequestId(request == null ? null : request.getRequestId());
        event.setSource(source);
        event.setUserMessage(request == null ? null : request.getMessage());
        event.setBeforeJson(toJson(before));
        event.setPatchJson(toJson(patch));
        event.setAfterJson(toJson(after));
        event.setStatus(status);
        event.setErrorMessage(errorMessage);
        event.setCreateTime(LocalDateTime.now());
        event.setModifyTime(LocalDateTime.now());
        eventMapper.insert(event);
    }

    private Map<String, Object> parseState(String json) {
        if (json == null || json.isBlank()) {
            return defaultState(null);
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (JsonProcessingException e) {
            return defaultState(null);
        }
    }

    private Map<String, Object> extractJson(String text) {
        if (text == null || text.isBlank()) {
            return Map.of();
        }
        String json = text.trim();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start >= 0 && end > start) {
            json = json.substring(start, end + 1);
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (JsonProcessingException e) {
            return Map.of();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private String scope(AiChatSession session) {
        return session == null || session.getConversationScope() == null ? "" : session.getConversationScope();
    }

    private AiChatSession findShellSession(AiChatSession session) {
        if (sessionMapper == null
                || session == null
                || session.getUserId() == null
                || session.getShellId() == null) {
            return null;
        }
        return sessionMapper.selectOne(new LambdaQueryWrapper<AiChatSession>()
                .eq(AiChatSession::getUserId, session.getUserId())
                .eq(AiChatSession::getShellId, session.getShellId())
                .eq(AiChatSession::getConversationScope, "shell")
                .eq(AiChatSession::getComponentKey, ""));
    }

    private Map<String, Object> mergeInheritedState(Map<String, Object> inherited,
                                                    Map<String, Object> local) {
        Map<String, Object> merged = new LinkedHashMap<>(defaultState(null));
        merged.putAll(inherited == null ? Map.of() : inherited);
        mergeSection(merged, local, "confirmed");
        mergeSection(merged, local, "candidates");
        mergeSection(merged, local, "rejected");
        mergeSection(merged, local, "nodes");
        mergeSection(merged, local, "operations");
        mergeList(merged, local, "missing");
        mergeList(merged, local, "notes");
        if (local != null && local.get("intent") instanceof Map<?, ?> intent && hasMeaningfulIntent(intent)) {
            merged.put("intent", new LinkedHashMap<>((Map<String, Object>) intent));
        }
        copyIfPresent(merged, local, "scope");
        copyIfPresent(merged, local, "componentKey");
        copyIfPresent(merged, local, "componentType");
        copyIfPresent(merged, local, "lastRequestId");
        copyIfPresent(merged, local, "lastUserMessage");
        copyIfPresent(merged, local, "updatedAt");
        applyCorrectionPriority(merged);
        return merged;
    }

    private void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (source != null && source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    private boolean hasMeaningfulIntent(Map<?, ?> intent) {
        Object actionHint = intent.get("actionHint");
        if (actionHint != null) {
            String text = String.valueOf(actionHint).trim();
            if (!text.isBlank() && !"none".equalsIgnoreCase(text)) {
                return true;
            }
        }
        Object confidence = intent.get("confidence");
        if (confidence instanceof Number number && number.doubleValue() > 0.0) {
            return true;
        }
        Object reason = intent.get("reason");
        return reason != null && !String.valueOf(reason).trim().isBlank();
    }

    private String componentKey(AiChatSession session) {
        return session == null || session.getComponentKey() == null ? "" : session.getComponentKey();
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private String abbreviate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength) + "...";
    }
}
