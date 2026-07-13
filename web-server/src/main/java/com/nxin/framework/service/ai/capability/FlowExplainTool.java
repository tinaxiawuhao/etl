package com.nxin.framework.service.ai.capability;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FlowExplainTool extends FlowToolSupport {
    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "flow.explain",
                """
                解释当前全局流程或画布的作用、主要节点和数据流向，返回说明文本。

                参数：
                - explainFocus：可选。解释重点，例如 nodes、data_flow、risks、business_summary。

                边界：只返回说明文本；不生成 patch、不保存、不执行任务。没有 canvasSnapshot 时返回无画布说明，不生成流程草图。
                """,
                Map.of("explainFocus", "可选。解释重点，例如 nodes、data_flow、risks、business_summary。"),
                AiToolMetadata.of("FLOW", "flow", "EXPLAIN_FLOW", List.of("GLOBAL_FLOW"), List.of("TEXT"), false, false, 70, List.of("只解释当前画布、节点职责或数据流向时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return shellScope(context);
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        String snapshot = context.request() == null ? "" : nullSafe(context.request().getCanvasSnapshot());
        Map<String, Object> canvasGraph = asMap(context.nodeContext().get("canvasGraph"));
        List<Map<String, Object>> nodes = mapList(canvasGraph.get("nodes"));
        List<Map<String, Object>> edges = mapList(canvasGraph.get("edges"));
        if (nodes.isEmpty() && snapshot.isBlank()) {
            return AiToolResult.text("当前流程还没有可解释的画布内容。可以先生成流程草图或画布。");
        }
        if (nodes.isEmpty()) {
            return AiToolResult.text("当前流程已有画布内容。请结合当前画布快照，说明主要节点职责、上下游关系、数据流向以及需要重点关注的风险点。");
        }
        Map<String, Object> report = buildReport(nodes, edges);
        return AiToolResult.text(renderReport(report), Map.of("explanationReport", report));
    }

    private Map<String, Object> buildReport(List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        Map<String, Map<String, Object>> nodeById = new LinkedHashMap<>();
        List<Map<String, Object>> explainedNodes = new ArrayList<>();
        for (Map<String, Object> node : nodes) {
            String id = nullSafe(node.get("id"));
            if (id.isBlank()) {
                continue;
            }
            String title = titleOf(node);
            String componentType = nullSafe(node.get("componentType"));
            Map<String, Object> explained = new LinkedHashMap<>();
            explained.put("nodeId", id);
            explained.put("title", title);
            explained.put("componentType", componentType);
            explained.put("role", roleOf(title, componentType));
            explainedNodes.add(explained);
            nodeById.put(id, node);
        }

        List<Map<String, Object>> dataFlows = new ArrayList<>();
        for (Map<String, Object> edge : edges) {
            String from = firstNonBlank(edge.get("from"), edge.get("source"), edge.get("sourceNodeId"));
            String to = firstNonBlank(edge.get("to"), edge.get("target"), edge.get("targetNodeId"));
            Map<String, Object> fromNode = nodeById.get(from);
            Map<String, Object> toNode = nodeById.get(to);
            if (fromNode == null || toNode == null) {
                continue;
            }
            dataFlows.add(Map.of(
                    "fromNodeId", from,
                    "fromTitle", titleOf(fromNode),
                    "toNodeId", to,
                    "toTitle", titleOf(toNode)
            ));
        }

        List<Map<String, Object>> branches = new ArrayList<>();
        List<String> risks = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        List<Map<String, Object>> confirmableFlowEditIntents = new ArrayList<>();
        for (Map<String, Object> node : nodes) {
            List<String> outgoing = stringList(node.get("outgoing"));
            if (outgoing.size() > 1) {
                List<String> targets = new ArrayList<>();
                for (String targetId : outgoing) {
                    Map<String, Object> target = nodeById.get(targetId);
                    if (target != null) {
                        targets.add(titleOf(target));
                    }
                }
                String title = titleOf(node);
                branches.add(Map.of(
                        "nodeId", nullSafe(node.get("id")),
                        "title", title,
                        "targets", targets
                ));
                risks.add("节点「" + title + "」存在多路分支，需要确认分支条件是否互斥、是否覆盖异常路径。");
                suggestions.add("可检查「" + title + "」后的分支命名、条件说明和异常输出，必要时补充合并或兜底分支。");
                confirmableFlowEditIntents.add(confirmableMergeBranchesIntent(node, title, outgoing));
            }
        }

        for (Map<String, Object> node : nodes) {
            if (stringList(node.get("incoming")).isEmpty()) {
                risks.add("源头节点「" + titleOf(node) + "」需要确认数据源、权限和字段口径。");
            }
            if (stringList(node.get("outgoing")).isEmpty()) {
                risks.add("终点节点「" + titleOf(node) + "」需要确认写入目标、幂等策略和失败处理。");
            }
        }
        if (suggestions.isEmpty()) {
            suggestions.add("当前画布结构较线性，可优先补齐关键节点配置、字段映射和运行前校验。");
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("nodes", explainedNodes);
        report.put("dataFlows", dataFlows);
        report.put("branches", branches);
        report.put("risks", risks);
        report.put("optimizationSuggestions", suggestions);
        report.put("confirmableFlowEditIntents", confirmableFlowEditIntents);
        return report;
    }

    private Map<String, Object> confirmableMergeBranchesIntent(Map<String, Object> node,
                                                               String title,
                                                               List<String> outgoing) {
        String nodeId = nullSafe(node.get("id"));
        Map<String, Object> flowEditIntent = new LinkedHashMap<>();
        flowEditIntent.put("editType", "merge_branches");
        flowEditIntent.put("target", Map.of(
                "branchNodeId", nodeId,
                "branchTargetNodeIds", outgoing
        ));
        Map<String, Object> merge = new LinkedHashMap<>();
        merge.put("strategy", "explicit_merge_required");
        flowEditIntent.put("merge", merge);
        flowEditIntent.put("reason", "为「" + title + "」后的多路分支增加显式汇合策略。");

        Map<String, Object> suggestion = new LinkedHashMap<>();
        suggestion.put("suggestionId", "merge-branches-" + nodeId);
        suggestion.put("title", "补充分支汇合策略");
        suggestion.put("description", "当前节点存在多路输出，建议确认是否需要显式汇合、兜底或异常分支。");
        suggestion.put("requiresConfirmation", true);
        suggestion.put("compilerSupported", false);
        suggestion.put("pendingFields", List.of("merge.componentType"));
        suggestion.put("flowEditIntent", flowEditIntent);
        return suggestion;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, Object>) map);
            }
        }
        return result;
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            String text = nullSafe(item);
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result;
    }

    private String titleOf(Map<String, Object> node) {
        String title = nullSafe(node.get("title"));
        if (!title.isBlank()) {
            return title;
        }
        String id = nullSafe(node.get("id"));
        return id.isBlank() ? "未命名节点" : id;
    }

    private String roleOf(String title, String componentType) {
        if (componentType.isBlank()) {
            return "执行「" + title + "」对应的数据处理步骤。";
        }
        return "通过 " + componentType + " 执行「" + title + "」对应的数据处理步骤。";
    }

    private String firstNonBlank(Object... values) {
        for (Object value : values) {
            String text = nullSafe(value);
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private String renderReport(Map<String, Object> report) {
        StringBuilder text = new StringBuilder("当前流程解释：\n");
        text.append("\n节点职责：\n");
        for (Map<String, Object> node : (List<Map<String, Object>>) report.getOrDefault("nodes", List.of())) {
            text.append("- ")
                    .append(node.get("title"))
                    .append("：")
                    .append(node.get("role"))
                    .append('\n');
        }
        text.append("\n数据流：\n");
        List<Map<String, Object>> flows = (List<Map<String, Object>>) report.getOrDefault("dataFlows", List.of());
        if (flows.isEmpty()) {
            text.append("- 暂未识别到节点连线。\n");
        } else {
            for (Map<String, Object> flow : flows) {
                text.append("- ")
                        .append(flow.get("fromTitle"))
                        .append(" -> ")
                        .append(flow.get("toTitle"))
                        .append('\n');
            }
        }
        text.append("\n分支汇合：\n");
        List<Map<String, Object>> branches = (List<Map<String, Object>>) report.getOrDefault("branches", List.of());
        if (branches.isEmpty()) {
            text.append("- 暂未识别到多路分支。\n");
        } else {
            for (Map<String, Object> branch : branches) {
                text.append("- ")
                        .append(branch.get("title"))
                        .append(" 分支到 ")
                        .append(branch.get("targets"))
                        .append('\n');
            }
        }
        text.append("\n风险：\n");
        for (String risk : (List<String>) report.getOrDefault("risks", List.of())) {
            text.append("- ").append(risk).append('\n');
        }
        text.append("\n优化建议：\n");
        for (String suggestion : (List<String>) report.getOrDefault("optimizationSuggestions", List.of())) {
            text.append("- ").append(suggestion).append('\n');
        }
        List<Map<String, Object>> confirmableIntents = (List<Map<String, Object>>) report.getOrDefault("confirmableFlowEditIntents", List.of());
        if (!confirmableIntents.isEmpty()) {
            text.append("\n可确认优化候选：\n");
            for (Map<String, Object> suggestion : confirmableIntents) {
                text.append("- ")
                        .append(suggestion.get("title"))
                        .append("：需要用户确认后才会进入 Flow Edit IR。")
                        .append(Boolean.TRUE.equals(suggestion.get("compilerSupported")) ? "" : "当前编译器尚未支持自动应用。")
                        .append('\n');
            }
        }
        return text.toString();
    }
}
