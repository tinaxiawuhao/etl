package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.AiIrAuditTrailService;
import com.nxin.framework.service.ai.capability.AiCapabilityRegistry;
import com.nxin.framework.service.ai.capability.AiToolCall;
import com.nxin.framework.service.ai.capability.AiToolContext;
import com.nxin.framework.service.ai.capability.AiToolDefinition;
import com.nxin.framework.service.ai.capability.AiToolResult;
import com.nxin.framework.service.ai.ir.AiIrValidationResult;
import com.nxin.framework.service.ai.ir.NodeSemanticIntent;
import com.nxin.framework.service.ai.ir.NodeSemanticIrCompiler;
import com.nxin.framework.service.ai.ir.NodeSemanticIrSchemaRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NodeConfigOrchestrator {
    private final AiCapabilityPlanner capabilityPlanner;
    private final NodeSemanticIrCompiler semanticIrCompiler;
    private final NodeSemanticIrSchemaRegistry semanticIrSchemaRegistry;
    @Autowired(required = false)
    private AiIrAuditTrailService auditTrailService;

    public NodeConfigOrchestrator() {
        this(new AiCapabilityPlanner(), new NodeSemanticIrCompiler(), new NodeSemanticIrSchemaRegistry());
    }

    public NodeConfigOrchestrator(AiCapabilityPlanner capabilityPlanner) {
        this(capabilityPlanner, new NodeSemanticIrCompiler(), new NodeSemanticIrSchemaRegistry());
    }

    public NodeConfigOrchestrator(AiCapabilityPlanner capabilityPlanner,
                                  NodeSemanticIrCompiler semanticIrCompiler,
                                  NodeSemanticIrSchemaRegistry semanticIrSchemaRegistry) {
        this.capabilityPlanner = capabilityPlanner == null ? new AiCapabilityPlanner() : capabilityPlanner;
        this.semanticIrCompiler = semanticIrCompiler == null ? new NodeSemanticIrCompiler() : semanticIrCompiler;
        this.semanticIrSchemaRegistry = semanticIrSchemaRegistry == null ? new NodeSemanticIrSchemaRegistry() : semanticIrSchemaRegistry;
    }

    public List<NodeConfigStepResult> plan(List<FlowPlanConfigTask> tasks, List<AiToolDefinition> definitions) {
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }
        List<NodeConfigStepResult> results = new ArrayList<>();
        for (FlowPlanConfigTask task : tasks) {
            if (!task.bindingState().complete()) {
                results.add(new NodeConfigStepResult(
                        task.nodeId(),
                        task.componentType(),
                        "needs_resource_confirmation",
                        task.bindingState().missingResources(),
                        "",
                        Map.of(),
                        Map.of(),
                        "节点配置缺少必要配置事实：" + String.join("、", task.bindingState().missingResources())
                ));
                continue;
            }
            if (nodeConfigPlan(task).isEmpty()) {
                results.add(new NodeConfigStepResult(
                        task.nodeId(),
                        task.componentType(),
                        "unplanned",
                        List.of(),
                        "",
                        Map.of(),
                        Map.of(),
                        "组件 metadata 未声明节点配置计划，无法确定应调用的节点级能力。"
                ));
                continue;
            }
            Map<String, Object> configPlan = nodeConfigPlan(task);
            NodeSemanticIntent semanticIntent = semanticIrSchemaRegistry.normalize(
                    semanticIrCompiler.compile(task, configPlan),
                    configPlan
            );
            AiIrValidationResult validation = semanticIrSchemaRegistry.validate(semanticIntent, configPlan);
            if (!validation.valid()) {
                results.add(new NodeConfigStepResult(
                        task.nodeId(),
                        task.componentType(),
                        "invalid_ir",
                        List.of(),
                        "",
                        Map.of(),
                        Map.of(
                                "semanticIntent", semanticIntent,
                                "errors", validation.errors()
                        ),
                        String.join("；", validation.errors())
                ));
                continue;
            }
            AiTaskIntent intent = intent(task, semanticIntent);
            AiExecutionPlan plan = capabilityPlanner.plan(
                    new AiResourceBinding(intent, task.bindingState().boundResources(), List.of(), List.of(), "节点资源已确认。"),
                    definitions
            );
            results.add(new NodeConfigStepResult(
                    task.nodeId(),
                    task.componentType(),
                    plan.executable() ? "planned" : "unmatched",
                    List.of(),
                    plan.executable() ? plan.toolName() : "",
                    plan.executable() ? plan.arguments() : Map.of(),
                    Map.of("semanticIntent", semanticIntent),
                    plan.reason()
            ));
        }
        return results;
    }

    public List<NodeConfigStepResult> execute(List<FlowPlanConfigTask> tasks,
                                              AiToolContext baseContext,
                                              AiCapabilityRegistry capabilityRegistry) {
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }
        List<NodeConfigStepResult> results = new ArrayList<>();
        for (FlowPlanConfigTask task : tasks) {
            AiToolContext nodeContext = nodeContext(baseContext, task);
            List<AiToolDefinition> definitions = capabilityRegistry == null
                    ? List.of()
                    : capabilityRegistry.definitions(nodeContext);
            NodeConfigStepResult planned = plan(List.of(task), definitions).get(0);
            if (!"planned".equals(planned.status()) || capabilityRegistry == null) {
                results.add(planned);
                continue;
            }
            recordSemanticIntent(nodeContext, task, planned);
            AiToolResult result = capabilityRegistry.execute(
                    new AiToolCall(planned.toolName(), planned.arguments(), 0.9, planned.reason()),
                    nodeContext
            );
            results.add(new NodeConfigStepResult(
                    planned.nodeId(),
                    planned.componentType(),
                    result != null && result.applicable() ? "executed" : "execution_failed",
                    List.of(),
                    planned.toolName(),
                    planned.arguments(),
                    result == null ? Map.of() : result.payload(),
                    result == null ? "节点工具没有返回结果。" : result.text()
            ));
        }
        return results;
    }

    private void recordSemanticIntent(AiToolContext context, FlowPlanConfigTask task, NodeConfigStepResult planned) {
        if (auditTrailService == null || planned == null || planned.resultPayload() == null) {
            return;
        }
        Object semanticIntent = planned.resultPayload().get("semanticIntent");
        if (semanticIntent == null) {
            return;
        }
        Map<String, Object> artifact = new LinkedHashMap<>();
        artifact.put("nodeId", task == null ? "" : task.nodeId());
        artifact.put("componentType", task == null ? "" : task.componentType());
        artifact.put("componentName", task == null ? "" : task.nodeName());
        artifact.put("toolName", planned.toolName());
        artifact.put("semanticIntent", semanticIntent);
        auditTrailService.record(context, "node.config", "semantic_intent", artifact);
    }

    private AiToolContext nodeContext(AiToolContext baseContext, FlowPlanConfigTask task) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", task.nodeId());
        node.put("componentType", task.componentType());
        node.put("componentName", task.nodeName());
        node.put("form", task.component());
        node.putAll(task.bindingState().boundResources());
        Map<String, Object> semanticState = new LinkedHashMap<>(baseContext == null ? Map.of() : baseContext.semanticState());
        semanticState.put("flowPlanConfigTask", task.nodeId());
        return new AiToolContext(
                baseContext == null ? null : baseContext.session(),
                baseContext == null ? null : baseContext.request(),
                node,
                semanticState
        );
    }

    private AiTaskIntent intent(FlowPlanConfigTask task, NodeSemanticIntent semanticIntent) {
        Map<String, Object> configPlan = nodeConfigPlan(task);
        Map<String, Object> target = new LinkedHashMap<>();
        target.put("nodeId", task.nodeId());
        target.put("componentType", task.componentType());
        target.put("componentName", task.nodeName());
        target.putAll(semanticIntent.target());
        target.putAll(semanticIntent.payload());
        target.putAll(mapValue(configPlan.get("target")));
        target.putAll(mapValue(configPlan.get("arguments")));
        Map<String, Object> constraints = new LinkedHashMap<>(mapValue(configPlan.get("constraints")));
        constraints.putIfAbsent("semanticPayload", semanticIntent.payload());
        return new AiTaskIntent(
                "configure_component",
                semanticIntent.intentType(),
                goal(task),
                firstText(configPlan.get("capabilityDomain"), configPlan.get("capability_domain"), configPlan.get("domain")),
                firstText(configPlan.get("expectedArtifact"), configPlan.get("expected_artifact"), "node_form_suggestion"),
                firstText(configPlan.get("targetPath"), configPlan.get("target_path")),
                target,
                constraints,
                stringList(firstNonNull(configPlan.get("requiredCapabilities"), configPlan.get("required_capabilities"))),
                List.of(),
                0.9,
                "根据 flow_plan 配置节点 `" + task.nodeName() + "`。"
        );
    }

    private String goal(FlowPlanConfigTask task) {
        String purpose = text(task.purpose());
        if (!purpose.isBlank()) {
            return purpose;
        }
        return "配置节点：" + task.nodeName();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> nodeConfigPlan(FlowPlanConfigTask task) {
        if (task == null || task.component() == null) {
            return Map.of();
        }
        Object raw = firstNonNull(
                task.component().get("nodeConfigPlan"),
                task.component().get("node_config_plan"),
                task.component().get("configPlan"),
                task.component().get("config_plan")
        );
        if (!(raw instanceof Map<?, ?> values)) {
            return Map.of();
        }
        return new LinkedHashMap<>((Map<String, Object>) values);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object raw) {
        if (!(raw instanceof Map<?, ?> values)) {
            return Map.of();
        }
        return new LinkedHashMap<>((Map<String, Object>) values);
    }

    private List<String> stringList(Object raw) {
        if (!(raw instanceof Iterable<?> values)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object value : values) {
            String text = String.valueOf(value == null ? "" : value).trim();
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result;
    }

    private Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = value == null ? "" : String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private String text(String value) {
        return value == null ? "" : value.trim();
    }
}
