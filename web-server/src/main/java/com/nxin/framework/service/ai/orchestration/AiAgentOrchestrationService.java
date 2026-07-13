package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.AiScopeResolver;
import com.nxin.framework.service.ai.capability.AiCapabilityRegistry;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolResult;
import com.nxin.framework.service.ai.intent.contract.AiIntentContract;
import com.nxin.framework.service.ai.intent.contract.AiIntentContractMapper;
import com.nxin.framework.service.ai.intent.contract.AiIntentContractValidator;
import com.nxin.framework.service.ai.intent.contract.AiScopePolicy;
import com.nxin.framework.service.ai.intent.contract.AiUtteranceFactExtractor;
import com.nxin.framework.service.ai.intent.contract.AiUtteranceFacts;
import com.nxin.framework.service.ai.intent.AiIntentResolveService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class AiAgentOrchestrationService {
    @Autowired(required = false)
    private AiIntentResolveService intentResolveService;
    @Autowired(required = false)
    private AiResourceBindingService resourceBindingService;
    @Autowired(required = false)
    private AiCapabilityPlanner capabilityPlanner;
    @Autowired(required = false)
    private AiCapabilityRegistry capabilityRegistry;
    @Autowired(required = false)
    private AiResultValidationService resultValidationService;
    @Autowired(required = false)
    private AiClarificationService clarificationService;
    @Autowired(required = false)
    private AiIntentContractMapper intentContractMapper;
    @Autowired(required = false)
    private AiIntentContractValidator intentContractValidator;
    @Autowired(required = false)
    private AiScopePolicy scopePolicy;
    @Autowired(required = false)
    private AiUtteranceFactExtractor utteranceFactExtractor;

    public AiToolResult run(AiToolContext context, List<AiToolDefinition> definitions) {
        if (intentResolveService == null
                || resourceBindingService == null
                || capabilityPlanner == null
                || capabilityRegistry == null
                || resultValidationService == null
                || clarificationService == null) {
            return null;
        }
        AiTaskIntent intent = intentResolveService.resolveTaskIntent(context, definitions);
        log.info("AI标准编排意图 requestId={}, taskKind={}, action={}, expectedArtifact={}, targetPath={}, confidence={}",
                requestId(context), intent.taskKind(), intent.action(), intent.expectedArtifact(), intent.targetPath(), intent.confidence());
        if (isUnmatchedIntent(intent)) {
            log.info("AI标准编排跳过 requestId={}, reason={}", requestId(context), intent.reason());
            return null;
        }
        if (isClarificationIntent(intent) || intent.confidence() < 0.75) {
            return clarificationService.fromIntent(intent);
        }
        AiToolResult contractResult = tryContractPath(context, definitions, intent);
        if (contractResult != null) {
            return contractResult;
        }
        if (AiScopeResolver.isNodeScoped(context)) {
            log.info("节点AI标准 Contract path 未产生可执行结果，停止旧 ResourceBinding 工具选择 requestId={}", requestId(context));
            return null;
        }
        AiResourceBinding binding = resourceBindingService.bind(intent, context);
        if (!binding.complete()) {
            return clarificationService.fromIntent(new AiTaskIntent(
                    intent.taskKind(),
                    intent.action(),
                    intent.goal(),
                    intent.capabilityDomain(),
                    intent.expectedArtifact(),
                    intent.targetPath(),
                    intent.target(),
                    intent.constraints(),
                    intent.requiredCapabilities(),
                    binding.missing().isEmpty() ? binding.ambiguities() : binding.missing(),
                    intent.confidence(),
                    binding.reason()
            ));
        }
        AiExecutionPlan plan = capabilityPlanner.plan(binding, definitions);
        if (!plan.executable()) {
            return clarificationService.fromPlan(plan);
        }
        AiToolResult result = capabilityRegistry.execute(plan.toToolCall(), context);
        AiResultValidation validation = resultValidationService.validate(plan, result);
        if (!validation.success()) {
            return clarificationService.fromValidation(validation, plan);
        }
        return result;
    }

    private AiToolResult tryContractPath(AiToolContext context,
                                         List<AiToolDefinition> definitions,
                                         AiTaskIntent intent) {
        if (intentContractMapper == null
                || intentContractValidator == null
                || scopePolicy == null) {
            return null;
        }
        AiIntentContract contract = intentContractMapper.map(intent, context);
        contract = scopePolicy.apply(contract);
        AiUtteranceFacts facts = utteranceFactExtractor == null
                ? AiUtteranceFacts.empty()
                : utteranceFactExtractor.extract(context, contract);
        log.info("AI标准编排 Contract requestId={}, scope={}, subject={}, domain={}, operation={}, artifact={}, inputs={}, outputTarget={}, factsTables={}, factsHasSql={}",
                requestId(context), contract.scope(), contract.subject(), contract.domain(), contract.operation(),
                contract.artifact(), contract.inputs(), contract.outputTarget(),
                facts.explicitTableNames(), facts.currentNodeHasSqlResource());
        var validation = intentContractValidator.validate(contract);
        if (!validation.valid()) {
            log.info("AI标准编排 Contract 校验失败 requestId={}, errors={}", requestId(context), validation.errors());
            return clarificationService.fromIntent(new AiTaskIntent(
                    "ask_clarification",
                    "INTENT_CONTRACT_INVALID",
                    intent.goal(),
                    intent.capabilityDomain(),
                    intent.expectedArtifact(),
                    intent.targetPath(),
                    intent.target(),
                    intent.constraints(),
                    intent.requiredCapabilities(),
                    validation.errors(),
                    intent.confidence(),
                    "Intent Contract 校验失败。"
            ));
        }
        if (!validation.warnings().isEmpty()) {
            log.info("AI标准编排 Contract 校验警告 requestId={}, warnings={}", requestId(context), validation.warnings());
        }
        if (!shouldUseContractPath(contract)) {
            log.info("AI标准编排 Contract path 跳过 requestId={}, reason=unsupported_contract, operation={}, artifact={}",
                    requestId(context), contract.operation(), contract.artifact());
            return null;
        }
        AiExecutionPlan plan = capabilityPlanner.plan(contract, definitions, facts);
        log.info("AI标准编排 Plan requestId={}, executable={}, tool={}, expectedArtifact={}, targetPath={}, arguments={}, reason={}",
                requestId(context), plan.executable(), plan.toolName(), plan.expectedArtifact(),
                plan.targetPath(), plan.arguments(), plan.reason());
        if (!plan.executable()) {
            return null;
        }
        AiToolResult result = capabilityRegistry.execute(plan.toToolCall(), context);
        AiResultValidation resultValidation = resultValidationService.validate(plan, result);
        if (!resultValidation.success()) {
            return clarificationService.fromValidation(resultValidation, plan);
        }
        return result;
    }

    private boolean shouldUseContractPath(AiIntentContract contract) {
        if (contract == null) {
            return false;
        }
        return contract.nodeScoped()
                || "propose_flow_change".equalsIgnoreCase(contract.operation());
    }

    private String requestId(AiToolContext context) {
        return context == null || context.request() == null ? "" : context.request().getRequestId();
    }

    private boolean isUnmatchedIntent(AiTaskIntent intent) {
        return intent == null || "unknown".equalsIgnoreCase(intent.taskKind());
    }

    private boolean isClarificationIntent(AiTaskIntent intent) {
        return intent != null && "ask_clarification".equalsIgnoreCase(intent.taskKind());
    }
}
