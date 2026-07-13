package com.nxin.framework.service.ai.orchestration;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FlowValidationService {
    private static final Pattern SQL_STATEMENT_PATTERN = Pattern.compile("^\\s*(select|insert|update|delete|merge|drop|truncate|alter|create|call)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SQL_TABLE_PATTERN = Pattern.compile("\\b(?:from|join|update|into)\\s+`?([A-Za-z_][A-Za-z0-9_\\.]*)`?", Pattern.CASE_INSENSITIVE);

    public FlowValidationReport validate(List<FlowPlanConfigTask> tasks,
                                         List<NodeConfigStepResult> nodeResults) {
        Map<String, NodeConfigStepResult> resultsByNode = resultsByNode(nodeResults);
        List<FlowValidationIssue> issues = new ArrayList<>();
        int configuredCount = 0;
        for (FlowPlanConfigTask task : tasks == null ? List.<FlowPlanConfigTask>of() : tasks) {
            NodeConfigStepResult result = resultsByNode.get(task.nodeId());
            validateTask(task, result, issues);
            if (result != null
                    && "executed".equals(result.status())
                    && !needsClarification(result)
                    && !requiresConfirmation(result)) {
                configuredCount++;
            }
        }
        for (NodeConfigStepResult result : nodeResults == null ? List.<NodeConfigStepResult>of() : nodeResults) {
            if (tasks == null || tasks.stream().noneMatch(task -> task.nodeId().equals(result.nodeId()))) {
                validateResult(result, issues);
            }
        }
        validateFlowContracts(tasks, issues);
        validateFieldReferences(tasks, issues);
        return new FlowValidationReport(issues.isEmpty(), tasks == null ? 0 : tasks.size(), configuredCount, issues);
    }

    private void validateTask(FlowPlanConfigTask task,
                              NodeConfigStepResult result,
                              List<FlowValidationIssue> issues) {
        if (!task.bindingState().missingResources().isEmpty()) {
            issues.add(issue(task.nodeId(), task.componentType(), "missing_resource",
                    "节点缺少必要资源：" + String.join("、", task.bindingState().missingResources()),
                    Map.of("missingResources", task.bindingState().missingResources())));
        }
        if (!task.bindingState().ambiguities().isEmpty()) {
            issues.add(issue(task.nodeId(), task.componentType(), "resource_ambiguity",
                    "节点存在候选配置事实需要确认：" + String.join("、", task.bindingState().ambiguities()),
                    Map.of(
                            "ambiguities", task.bindingState().ambiguities(),
                            "candidateResources", task.bindingState().candidateResources(),
                            "boundResources", task.bindingState().boundResources(),
                            "requiredResources", task.bindingState().requiredResources()
                    )));
        }
        if (!task.bindingState().complete()) {
            return;
        }
        if (result == null) {
            Map<String, Object> confirmedPatch = mapValue(task.component().get("confirmedNodeFormPatch"));
            if (!confirmedPatch.isEmpty()) {
                issues.add(issue(task.nodeId(), task.componentType(), "node_form_patch_pending_apply",
                        "节点已有用户确认的表单建议，等待前端应用或保存。",
                        Map.of("confirmedNodeFormPatch", confirmedPatch)));
                return;
            }
            issues.add(issue(task.nodeId(), task.componentType(), "node_not_configured",
                    "节点资源已完整，但尚未生成或执行配置。", Map.of()));
            return;
        }
        validateResult(result, issues);
    }

    private void validateResult(NodeConfigStepResult result, List<FlowValidationIssue> issues) {
        if ("needs_resource_confirmation".equals(result.status())) {
            issues.add(issue(result.nodeId(), result.componentType(), "missing_resource",
                    "节点配置缺少必要资源：" + String.join("、", result.missingResources()),
                    Map.of("missingResources", result.missingResources())));
            return;
        }
        if ("unmatched".equals(result.status())) {
            issues.add(issue(result.nodeId(), result.componentType(), "tool_unmatched",
                    "节点没有匹配到可执行配置工具。", Map.of("reason", result.reason())));
            return;
        }
        if ("unplanned".equals(result.status())) {
            issues.add(issue(result.nodeId(), result.componentType(), "node_config_unplanned",
                    "节点缺少 metadata 驱动的配置计划。", Map.of(
                            "reason", result.reason(),
                            "missingMetadata", List.of("formSchema.x-ai.nodeConfigPlan"),
                            "expectedMetadataShape", Map.of(
                                    "action", "节点级能力意图类型",
                                    "capabilityDomain", "节点级能力领域",
                                    "expectedArtifact", "期望节点级产物",
                                    "targetPath", "可选，目标表单路径",
                                    "arguments", "可选，节点配置计划参数",
                                    "constraints", "可选，节点配置约束",
                                    "requiredCapabilities", "可选，需要的能力标签"
                            )
                    )));
            return;
        }
        if ("invalid_ir".equals(result.status())) {
            issues.add(issue(result.nodeId(), result.componentType(), "node_semantic_ir_invalid",
                    result.reason().isBlank() ? "节点语义 IR 未通过 metadata schema 校验。" : result.reason(),
                    Map.of(
                            "reason", result.reason(),
                            "metadataPath", "formSchema.x-ai.nodeConfigPlan.semanticIrSchema",
                            "errors", result.resultPayload().getOrDefault("errors", List.of()),
                            "semanticIntent", result.resultPayload().getOrDefault("semanticIntent", Map.of()),
                            "suggestedOperation", "修正组件 metadata 中的 semanticIrSchema 或 nodeConfigPlan，使其与标准 Node Semantic IR payload/target 对齐。"
                    )));
            return;
        }
        if ("execution_failed".equals(result.status())) {
            issues.add(issue(result.nodeId(), result.componentType(), "execution_failed",
                    result.reason().isBlank() ? "节点配置工具执行失败。" : result.reason(), Map.of()));
            return;
        }
        if ("executed".equals(result.status()) && needsClarification(result)) {
            issues.add(issue(result.nodeId(), result.componentType(), "needs_clarification",
                    firstText(result.resultPayload().get("clarificationMessage"), result.resultPayload().get("explanation"), result.reason()),
                    result.resultPayload()));
            return;
        }
        if ("executed".equals(result.status()) && requiresConfirmation(result)) {
            issues.add(issue(result.nodeId(), result.componentType(), "node_form_patch_confirmation_required",
                    firstText(result.resultPayload().get("riskReason"), result.resultPayload().get("explanation"), "节点表单建议需要用户确认后才能应用。"),
                    Map.of(
                            "suggestions", result.resultPayload().getOrDefault("suggestions", List.of()),
                            "riskLevel", result.resultPayload().getOrDefault("riskLevel", ""),
                            "riskReason", result.resultPayload().getOrDefault("riskReason", ""),
                            "requiresConfirmation", true
                    )));
        }
    }

    private Map<String, NodeConfigStepResult> resultsByNode(List<NodeConfigStepResult> nodeResults) {
        Map<String, NodeConfigStepResult> result = new LinkedHashMap<>();
        for (NodeConfigStepResult item : nodeResults == null ? List.<NodeConfigStepResult>of() : nodeResults) {
            if (!item.nodeId().isBlank()) {
                result.put(item.nodeId(), item);
            }
        }
        return result;
    }

    private void validateFlowContracts(List<FlowPlanConfigTask> tasks, List<FlowValidationIssue> issues) {
        Map<String, FlowPlanConfigTask> tasksByNode = new LinkedHashMap<>();
        for (FlowPlanConfigTask task : tasks == null ? List.<FlowPlanConfigTask>of() : tasks) {
            tasksByNode.put(task.nodeId(), task);
        }
        for (FlowPlanConfigTask task : tasks == null ? List.<FlowPlanConfigTask>of() : tasks) {
            List<String> required = stringList(firstPresent(
                    flowContract(task).get("requiresUpstream"),
                    flowContract(task).get("requires_upstream"),
                    flowContract(task).get("consumes"),
                    flowContract(task).get("inputs")
            ));
            if (required.isEmpty()) {
                continue;
            }
            List<String> producedByUpstream = task.upstreamNodeIds().stream()
                    .map(tasksByNode::get)
                    .filter(upstream -> upstream != null)
                    .flatMap(upstream -> producedContracts(upstream).stream())
                    .distinct()
                    .toList();
            List<String> missing = required.stream()
                    .filter(item -> !producedByUpstream.contains(item))
                    .toList();
            if (!missing.isEmpty()) {
                issues.add(issue(task.nodeId(), task.componentType(), "upstream_contract_missing",
                        "节点缺少上游契约输出：" + String.join("、", missing),
                        Map.of(
                                "missingContracts", missing,
                                "requiredContracts", required,
                                "upstreamNodeIds", task.upstreamNodeIds(),
                                "upstreamProducedContracts", producedByUpstream
                        )));
            }
        }
    }

    private List<String> producedContracts(FlowPlanConfigTask task) {
        return stringList(firstPresent(
                flowContract(task).get("produces"),
                flowContract(task).get("outputs"),
                flowContract(task).get("produced")
        ));
    }

    private void validateFieldReferences(List<FlowPlanConfigTask> tasks, List<FlowValidationIssue> issues) {
        for (FlowPlanConfigTask task : tasks == null ? List.<FlowPlanConfigTask>of() : tasks) {
            Map<String, Object> flowContract = flowContract(task);
            Map<String, Object> lineageState = mapValue(task.component().get("lineageState"));
            if (flowContract.isEmpty()) {
                continue;
            }
            Map<String, Object> form = mapValue(firstPresent(
                    task.component().get("form"),
                    task.component().get("suggestedForm"),
                    task.component().get("suggested_form")
            ));
            if (form.isEmpty()) {
                continue;
            }
            if (!lineageState.isEmpty()) {
                validateFieldReferenceDeclarations(task, form, flowContract, lineageState, issues);
                validateFieldMappingDeclarations(task, form, flowContract, lineageState, issues);
            }
            validateSqlCheckDeclarations(task, form, flowContract, issues);
        }
    }

    private void validateFieldReferenceDeclarations(FlowPlanConfigTask task,
                                                    Map<String, Object> form,
                                                    Map<String, Object> flowContract,
                                                    Map<String, Object> lineageState,
                                                    List<FlowValidationIssue> issues) {
        for (Map<String, Object> declaration : mapList(flowContract.get("fieldReferences"))) {
            String path = firstTextOrBlank(declaration.get("formJsonPath"), declaration.get("path"));
            if (path.isBlank()) {
                continue;
            }
            List<String> values = fieldValues(valueAtPath(form, path));
            if (values.isEmpty()) {
                continue;
            }
            List<String> allowedFields = fieldsForScope(lineageState, firstTextOrBlank(declaration.get("scope"), declaration.get("fieldScope"), "available"));
            List<String> missing = values.stream()
                    .filter(value -> !allowedFields.contains(value))
                    .distinct()
                    .toList();
            if (missing.isEmpty()) {
                continue;
            }
            issues.add(warning(task.nodeId(), task.componentType(), "field_reference_missing",
                    "节点字段引用不在当前可用字段集合中：" + String.join("、", missing),
                    Map.of(
                            "formJsonPath", path,
                            "displayName", firstTextOrBlank(declaration.get("displayName"), declaration.get("fieldName")),
                            "fieldValue", missing.get(0),
                            "missingFields", missing,
                            "availableFields", allowedFields,
                            "lineageState", lineageState
                    )));
        }
    }

    private void validateFieldMappingDeclarations(FlowPlanConfigTask task,
                                                  Map<String, Object> form,
                                                  Map<String, Object> flowContract,
                                                  Map<String, Object> lineageState,
                                                  List<FlowValidationIssue> issues) {
        for (Map<String, Object> declaration : mapList(flowContract.get("fieldMappings"))) {
            String mappingPath = firstTextOrBlank(declaration.get("formJsonPath"), declaration.get("path"));
            String sourcePath = firstTextOrBlank(declaration.get("sourcePath"), declaration.get("sourceFieldPath"), "$.source");
            String targetPath = firstTextOrBlank(declaration.get("targetPath"), declaration.get("targetFieldPath"), "$.target");
            if (mappingPath.isBlank()) {
                continue;
            }
            List<Map<String, Object>> rows = mapList(valueAtPath(form, mappingPath));
            if (rows.isEmpty()) {
                continue;
            }
            List<String> sourceFields = fieldsForScope(lineageState, firstTextOrBlank(declaration.get("sourceScope"), "available"));
            List<String> targetFields = fieldsForScope(lineageState, firstTextOrBlank(declaration.get("targetScope"), "output"));
            List<String> invalidSourceFields = new ArrayList<>();
            List<String> invalidTargetFields = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                String source = firstTextOrBlank(valueAtPath(row, sourcePath));
                String target = firstTextOrBlank(valueAtPath(row, targetPath));
                if (!source.isBlank() && !sourceFields.contains(source) && !invalidSourceFields.contains(source)) {
                    invalidSourceFields.add(source);
                }
                if (!target.isBlank() && !targetFields.contains(target) && !invalidTargetFields.contains(target)) {
                    invalidTargetFields.add(target);
                }
            }
            if (invalidSourceFields.isEmpty() && invalidTargetFields.isEmpty()) {
                continue;
            }
            issues.add(warning(task.nodeId(), task.componentType(), "field_mapping_invalid",
                    "节点字段映射引用了不可用字段。",
                    Map.of(
                            "formJsonPath", mappingPath,
                            "sourcePath", sourcePath,
                            "targetPath", targetPath,
                            "invalidSourceFields", invalidSourceFields,
                            "invalidTargetFields", invalidTargetFields,
                            "availableFields", sourceFields,
                            "outputFields", targetFields,
                            "lineageState", lineageState
                    )));
        }
    }

    private List<String> fieldsForScope(Map<String, Object> lineageState, String scope) {
        String normalized = scope == null ? "" : scope.trim();
        if ("output".equalsIgnoreCase(normalized)
                || "target".equalsIgnoreCase(normalized)
                || "outputs".equalsIgnoreCase(normalized)) {
            return stringList(lineageState.get("outputFields"));
        }
        return stringList(lineageState.get("availableFields"));
    }

    private void validateSqlCheckDeclarations(FlowPlanConfigTask task,
                                              Map<String, Object> form,
                                              Map<String, Object> flowContract,
                                              List<FlowValidationIssue> issues) {
        for (Map<String, Object> declaration : mapList(flowContract.get("sqlChecks"))) {
            String path = firstTextOrBlank(declaration.get("formJsonPath"), declaration.get("path"));
            if (path.isBlank()) {
                continue;
            }
            String sql = firstTextOrBlank(valueAtPath(form, path));
            if (sql.isBlank()) {
                continue;
            }
            validateSqlStatement(task, path, sql, declaration, issues);
            validateSqlMetadata(task, path, sql, declaration, issues);
        }
    }

    private void validateSqlStatement(FlowPlanConfigTask task,
                                      String path,
                                      String sql,
                                      Map<String, Object> declaration,
                                      List<FlowValidationIssue> issues) {
        List<String> allowedStatements = stringList(firstPresent(
                declaration.get("allowedStatements"),
                declaration.get("allowed_statements")
        )).stream().map(String::toLowerCase).toList();
        if (allowedStatements.isEmpty()) {
            return;
        }
        String statementType = sqlStatementType(sql);
        if (statementType.isBlank() || allowedStatements.contains(statementType)) {
            return;
        }
        issues.add(warning(task.nodeId(), task.componentType(), "sql_safety_warning",
                "SQL 语句类型不在 metadata 允许范围内：" + statementType,
                Map.of(
                        "formJsonPath", path,
                        "statementType", statementType,
                        "allowedStatements", allowedStatements,
                        "sqlPreview", preview(sql)
                )));
    }

    private void validateSqlMetadata(FlowPlanConfigTask task,
                                     String path,
                                     String sql,
                                     Map<String, Object> declaration,
                                     List<FlowValidationIssue> issues) {
        List<String> knownTables = stringList(firstPresent(
                declaration.get("knownTables"),
                declaration.get("known_tables"),
                declaration.get("metadataTables"),
                declaration.get("metadata_tables")
        ));
        if (knownTables.isEmpty()) {
            return;
        }
        List<String> referencedTables = sqlReferencedTables(sql);
        List<String> unknownTables = referencedTables.stream()
                .filter(table -> !knownTables.contains(table))
                .distinct()
                .toList();
        if (unknownTables.isEmpty()) {
            return;
        }
        issues.add(warning(task.nodeId(), task.componentType(), "sql_metadata_table_missing",
                "SQL 引用了 metadata 未声明的表：" + String.join("、", unknownTables),
                Map.of(
                        "formJsonPath", path,
                        "referencedTables", referencedTables,
                        "unknownTables", unknownTables,
                        "knownTables", knownTables,
                        "sqlPreview", preview(sql)
                )));
    }

    private String sqlStatementType(String sql) {
        Matcher matcher = SQL_STATEMENT_PATTERN.matcher(sql == null ? "" : sql);
        return matcher.find() ? matcher.group(1).toLowerCase() : "";
    }

    private List<String> sqlReferencedTables(String sql) {
        Matcher matcher = SQL_TABLE_PATTERN.matcher(sql == null ? "" : sql);
        List<String> result = new ArrayList<>();
        while (matcher.find()) {
            String table = matcher.group(1);
            if (table != null && !table.isBlank() && !result.contains(table)) {
                result.add(table);
            }
        }
        return result;
    }

    private String preview(String text) {
        String normalized = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 160 ? normalized : normalized.substring(0, 157) + "...";
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> mapList(Object raw) {
        if (!(raw instanceof Iterable<?> items)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                result.add((Map<String, Object>) map);
            }
        }
        return result;
    }

    private List<String> fieldValues(Object raw) {
        if (raw instanceof Iterable<?> items) {
            List<String> result = new ArrayList<>();
            for (Object item : items) {
                String value = firstTextOrBlank(item);
                if (!value.isBlank() && !result.contains(value)) {
                    result.add(value);
                }
            }
            return result;
        }
        String value = firstTextOrBlank(raw);
        return value.isBlank() ? List.of() : List.of(value);
    }

    @SuppressWarnings("unchecked")
    private Object valueAtPath(Map<String, Object> source, String path) {
        if (source == null || source.isEmpty() || path == null || !path.startsWith("$.")) {
            return null;
        }
        Object current = source;
        for (String segment : path.substring(2).split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = ((Map<String, Object>) map).get(segment);
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> flowContract(FlowPlanConfigTask task) {
        if (task == null || task.component() == null) {
            return Map.of();
        }
        Object raw = firstPresent(
                task.component().get("flowContract"),
                task.component().get("flow_contract"),
                task.component().get("lineageContract"),
                task.component().get("lineage_contract")
        );
        return raw instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private boolean needsClarification(NodeConfigStepResult result) {
        Object value = result.resultPayload().get("clarificationRequired");
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private boolean requiresConfirmation(NodeConfigStepResult result) {
        Object value = result.resultPayload().get("requiresConfirmation");
        return value instanceof Boolean bool ? bool : "true".equalsIgnoreCase(String.valueOf(value));
    }

    private FlowValidationIssue issue(String nodeId,
                                      String componentType,
                                      String code,
                                      String message,
                                      Map<String, Object> details) {
        return new FlowValidationIssue(nodeId, componentType, code, "error", message, details);
    }

    private FlowValidationIssue warning(String nodeId,
                                        String componentType,
                                        String code,
                                        String message,
                                        Map<String, Object> details) {
        return new FlowValidationIssue(nodeId, componentType, code, "warning", message, details);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object raw) {
        return raw instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "节点配置仍需补充信息。";
    }

    private String firstTextOrBlank(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private List<String> stringList(Object raw) {
        if (!(raw instanceof Iterable<?> items)) {
            String text = raw == null ? "" : String.valueOf(raw).trim();
            return text.isBlank() ? List.of() : List.of(text);
        }
        List<String> result = new ArrayList<>();
        for (Object item : items) {
            String text = item == null ? "" : String.valueOf(item).trim();
            if (!text.isBlank() && !result.contains(text)) {
                result.add(text);
            }
        }
        return result;
    }
}
