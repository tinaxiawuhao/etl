package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.kettle.ComponentMeta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class AiFlowPlanningService {
    private static final Logger log = LoggerFactory.getLogger(AiFlowPlanningService.class);

    /**
     * 关键词→category 预匹配规则。
     * 命中任一关键词即纳入对应 category；多 category 可同时命中。
     * 未命中任何规则时回退全量，保证不丢组件。
     */
    private static final List<CategoryRule> CATEGORY_RULES = List.of(
            new CategoryRule("stepInput", "输入", "读取", "读取数据", "表输入", "csv", "excel",
                    "json", "文件输入", "数据源", "查询数据", "数据抽取"),
            new CategoryRule("stepOutput", "输出", "写入", "写入数据", "表输出", "插入", "更新",
                    "删除", "合并", "输出到", "导出", "落库", "同步"),
            new CategoryRule("stepConvert", "转换", "字段选择", "过滤", "计算", "字符串",
                    "拆分", "合并", "替换", "去重", "排序", "分组", "值映射", "常量",
                    "类型转换", "剪切", "扁平化", "行列转换"),
            new CategoryRule("stepProcess", "流程", "分支", "switch", "case", "检测",
                    "阻塞", "空操作", "邮件", "日志"),
            new CategoryRule("stepConnect", "连接", "join", "合并流", "追加", "交集",
                    "差集", "记录合并", "排序合并"),
            new CategoryRule("stepLookup", "查询", "lookup", "流查找", "数据库查询",
                    "数据库连接", "rest", "http"),
            new CategoryRule("stepWarehouse", "数据仓库", "维度", "缓慢变化维",
                    "scd", "组合查询", "代理键"),
            new CategoryRule("stepScript", "脚本", "java", "javascript", "js",
                    "执行sql", "变量", "获取变量", "设置变量", "复制到结果"),
            new CategoryRule("streaming", "流处理", "kafka", "jms", "消息队列",
                    "实时", "流消费", "流生产"),
            new CategoryRule("entryCommon", "作业", "开始", "成功", "空操作",
                    "转换调用", "作业调用"),
            new CategoryRule("fileTransfer", "文件传输", "ftp", "sftp", "上传",
                    "下载", "文件传输")
    );

    /** 至少命中这么多 category 才走预匹配；否则回退全量避免丢组件。 */
    private static final int MIN_MATCHED_CATEGORIES = 1;

    /** 预匹配时额外纳入的"流程控制类"兜底 category，避免过滤/分支类组件被遗漏。 */
    private static final Set<String> ALWAYS_INCLUDE_CATEGORIES = Set.of("stepConvert", "stepProcess");

    @Autowired
    private AiComponentCatalogService componentCatalogService;
    @Autowired
    private PromptTemplateService promptTemplateService;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private FlowPlanParser flowPlanParser;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private SysConfigService sysConfigService;

    private static final String CONFIG_KEY_MAX_REPAIR_ATTEMPTS = "ai.flow-planning.max-repair-attempts";
    private static final int DEFAULT_MAX_REPAIR_ATTEMPTS = 2;

    public AiAssistantService.AiResponse plan(AiChatDtos.Chat request, String currentShellCategory) {
        String promptVersions = promptTemplateService.getVersionSnapshot();
        java.util.Set<String> allowedTypes = componentCatalogService.allowedComponentTypes(currentShellCategory);
        java.util.Map<String, Integer> maxInputMap = buildMaxInputMap(currentShellCategory);
        java.util.Map<String, java.util.List<PrerequisiteConstraint>> prerequisitesMap = buildPrerequisitesMap();
        int maxAttempts = resolveMaxRepairAttempts();
        List<FlowWarning> violations = java.util.List.of();
        AiAssistantService.AiResponse response = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String prompt = buildPlanningPrompt(request, currentShellCategory,
                    violations.stream().map(FlowWarning::message).toList());
            String modelResponse = modelClient.complete(prompt, request.getMessage());
            response = flowPlanParser.parse(modelResponse, promptVersions, allowedTypes);
            if (!"flow_plan".equals(response.commandType())) {
                return response;
            }
            violations = validateMaxInput(response.commandPayload(), maxInputMap);
            if (violations.isEmpty()) {
                break;
            }
            log.warn("AI 流程规划入边数校验失败 attempt={}/{}, violations={}", attempt, maxAttempts, violations);
        }
        // 收集所有警告（入边数 + 前置组件），附带在 flow_plan 响应中供前端展示
        java.util.List<FlowWarning> allWarnings = new java.util.ArrayList<>(violations);
        allWarnings.addAll(validatePrerequisites(response.commandPayload(), prerequisitesMap));
        if (!allWarnings.isEmpty()) {
            response = attachWarnings(response, allWarnings);
        }
        return response;
    }

    private int resolveMaxRepairAttempts() {
        String raw = sysConfigService == null ? null : sysConfigService.get(CONFIG_KEY_MAX_REPAIR_ATTEMPTS);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MAX_REPAIR_ATTEMPTS;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            return value > 0 ? value : DEFAULT_MAX_REPAIR_ATTEMPTS;
        } catch (NumberFormatException ignored) {
            return DEFAULT_MAX_REPAIR_ATTEMPTS;
        }
    }

    private java.util.Map<String, Integer> buildMaxInputMap(String shellType) {
        return componentCatalogService.listAllComponents().stream()
                .filter(component -> component.getMaxInput() != null)
                .collect(java.util.stream.Collectors.toMap(
                        ComponentMeta::getComponentType,
                        ComponentMeta::getMaxInput,
                        (a, b) -> a,
                        java.util.LinkedHashMap::new
                ));
    }

    @SuppressWarnings("unchecked")
    private List<FlowWarning> validateMaxInput(Map<String, Object> payload, java.util.Map<String, Integer> maxInputMap) {
        if (maxInputMap == null || maxInputMap.isEmpty()) {
            return java.util.List.of();
        }
        Map<String, String> idToType = new java.util.LinkedHashMap<>();
        Map<String, String> idToName = new java.util.LinkedHashMap<>();
        Object components = payload.get("components");
        if (components instanceof Iterable<?> rawComponents) {
            for (Object raw : rawComponents) {
                if (raw instanceof Map<?, ?> component) {
                    String id = textOf(component.get("id"));
                    String type = textOf(component.get("componentType"));
                    String name = textOf(component.get("name"));
                    if (!id.isBlank() && !type.isBlank()) {
                        idToType.put(id, type);
                        idToName.put(id, name.isBlank() ? id : name);
                    }
                }
            }
        }
        Map<String, List<String>> incomingByNode = new java.util.LinkedHashMap<>();
        Object edges = payload.get("edges");
        if (edges instanceof Iterable<?> rawEdges) {
            for (Object raw : rawEdges) {
                if (raw instanceof Map<?, ?> edge) {
                    String from = textOf(edge.get("from"));
                    String to = textOf(edge.get("to"));
                    if (!to.isBlank()) {
                        incomingByNode.computeIfAbsent(to, k -> new java.util.ArrayList<>()).add(from);
                    }
                }
            }
        }
        List<FlowWarning> violations = new java.util.ArrayList<>();
        for (Map.Entry<String, List<String>> entry : incomingByNode.entrySet()) {
            String nodeId = entry.getKey();
            int actual = entry.getValue().size();
            String componentType = idToType.get(nodeId);
            if (componentType == null) {
                continue;
            }
            Integer maxInput = maxInputMap.get(componentType);
            if (maxInput == null || maxInput < 0) {
                continue;
            }
            if (actual > maxInput) {
                String nodeName = idToName.getOrDefault(nodeId, nodeId);
                List<String> fromNames = new java.util.ArrayList<>();
                for (String fromId : entry.getValue()) {
                    fromNames.add(idToName.getOrDefault(fromId, fromId));
                }
                violations.add(new FlowWarning(
                        nodeId, componentType, nodeName, "max_input_exceeded",
                        String.format("节点「%s」(%s) 最多允许 %d 条入边，当前有 %d 条（来自：%s）",
                                nodeName, componentType, maxInput, actual, String.join("、", fromNames))
                ));
            }
        }
        return violations;
    }

    @SuppressWarnings("unchecked")
    private List<FlowWarning> validatePrerequisites(Map<String, Object> payload,
                                                      java.util.Map<String, java.util.List<PrerequisiteConstraint>> prerequisitesMap) {
        if (prerequisitesMap == null || prerequisitesMap.isEmpty()) {
            return java.util.List.of();
        }
        Map<String, String> idToType = new java.util.LinkedHashMap<>();
        Map<String, String> idToName = new java.util.LinkedHashMap<>();
        Object components = payload.get("components");
        if (components instanceof Iterable<?> rawComponents) {
            for (Object raw : rawComponents) {
                if (raw instanceof Map<?, ?> component) {
                    String id = textOf(component.get("id"));
                    String type = textOf(component.get("componentType"));
                    String name = textOf(component.get("name"));
                    if (!id.isBlank() && !type.isBlank()) {
                        idToType.put(id, type);
                        idToName.put(id, name.isBlank() ? id : name);
                    }
                }
            }
        }
        Map<String, List<String>> incomingByNode = new java.util.LinkedHashMap<>();
        Object edges = payload.get("edges");
        if (edges instanceof Iterable<?> rawEdges) {
            for (Object raw : rawEdges) {
                if (raw instanceof Map<?, ?> edge) {
                    String from = textOf(edge.get("from"));
                    String to = textOf(edge.get("to"));
                    if (!to.isBlank()) {
                        incomingByNode.computeIfAbsent(to, k -> new java.util.ArrayList<>()).add(from);
                    }
                }
            }
        }
        List<FlowWarning> warnings = new java.util.ArrayList<>();
        for (Map.Entry<String, List<String>> entry : incomingByNode.entrySet()) {
            String nodeId = entry.getKey();
            String componentType = idToType.get(nodeId);
            if (componentType == null) {
                continue;
            }
            java.util.List<PrerequisiteConstraint> constraints = prerequisitesMap.get(componentType);
            if (constraints == null || constraints.isEmpty()) {
                continue;
            }
            String nodeName = idToName.getOrDefault(nodeId, nodeId);
            for (PrerequisiteConstraint constraint : constraints) {
                if (!"requires_predecessor".equals(constraint.type())
                        || !"required".equals(constraint.severity())) {
                    continue;
                }
                String requiredType = constraint.componentType();
                if (requiredType == null || requiredType.isBlank()) {
                    continue;
                }
                List<String> unmatched = new java.util.ArrayList<>();
                for (String fromId : entry.getValue()) {
                    String fromType = idToType.get(fromId);
                    if (!requiredType.equals(fromType)) {
                        unmatched.add(idToName.getOrDefault(fromId, fromId));
                    }
                }
                if (!unmatched.isEmpty()) {
                    warnings.add(new FlowWarning(
                            nodeId, componentType, nodeName, "prerequisite_missing",
                            String.format("节点「%s」(%s) 要求每路入口流直接来自 %s，以下入口未满足：%s",
                                    nodeName, componentType, requiredType, String.join("、", unmatched))
                    ));
                }
            }
        }
        return warnings;
    }

    private java.util.Map<String, java.util.List<PrerequisiteConstraint>> buildPrerequisitesMap() {
        return componentCatalogService.listAllComponents().stream()
                .filter(c -> c.getPrerequisites() != null && !c.getPrerequisites().isBlank())
                .collect(java.util.stream.Collectors.toMap(
                        ComponentMeta::getComponentType,
                        c -> parsePrerequisites(c.getPrerequisites()),
                        (a, b) -> a,
                        java.util.LinkedHashMap::new
                ));
    }

    private java.util.List<PrerequisiteConstraint> parsePrerequisites(String json) {
        try {
            List<?> raw = objectMapper.readValue(json, List.class);
            java.util.List<PrerequisiteConstraint> result = new java.util.ArrayList<>();
            for (Object item : raw) {
                if (item instanceof Map<?, ?> m) {
                    result.add(new PrerequisiteConstraint(
                            textOf(m.get("type")),
                            textOf(m.get("componentType")),
                            textOf(m.get("severity")),
                            textOf(m.get("reason"))
                    ));
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("解析 prerequisites 失败: {}", e.getMessage());
            return java.util.List.of();
        }
    }

    private AiAssistantService.AiResponse attachWarnings(AiAssistantService.AiResponse response,
                                                          List<FlowWarning> warnings) {
        List<Map<String, Object>> warningList = new java.util.ArrayList<>();
        for (FlowWarning w : warnings) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("nodeId", w.nodeId());
            map.put("nodeType", w.nodeType());
            map.put("nodeName", w.nodeName());
            map.put("code", w.code());
            map.put("message", w.message());
            warningList.add(map);
        }
        Map<String, Object> enrichedPayload = new LinkedHashMap<>(response.commandPayload());
        enrichedPayload.put("warnings", warningList);
        return new AiAssistantService.AiResponse(
                response.text(), response.commandType(), enrichedPayload,
                response.canvasXml(), response.promptVersions()
        );
    }

    private record FlowWarning(String nodeId, String nodeType, String nodeName, String code, String message) {
        @Override
        public String toString() { return message; }
    }

    private record PrerequisiteConstraint(String type, String componentType, String severity, String reason) {}

    private String textOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    // ---- 规划提示词构建 ----

    private String buildPlanningPrompt(AiChatDtos.Chat request, String currentShellCategory) {
        return buildPlanningPrompt(request, currentShellCategory, java.util.List.of());
    }

    private String buildPlanningPrompt(AiChatDtos.Chat request,
                                       String currentShellCategory,
                                       List<String> violations) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("currentShellCategory", currentShellCategory);
        context.put("userMessage", request.getMessage());
        context.put("hasCanvasSnapshot", request.getCanvasSnapshot() != null && !request.getCanvasSnapshot().isBlank());
        Map<String, Object> templates = new LinkedHashMap<>();
        templates.put("header", promptTemplateService.getHeaderPrompt());
        templates.put("footer", promptTemplateService.getFooterPrompt());
        context.put("templates", templates);
        context.put("orchestrationContext", request.getOrchestrationContext());

        // 关键词预匹配：按用户消息命中 category，只把相关 category 的组件塞 prompt
        Map<String, List<Map<String, Object>>> allComponents =
                componentCatalogService.listComponentsForPlanningGrouped(currentShellCategory);
        Map<String, List<Map<String, Object>>> filteredComponents =
                filterByMatchedCategories(allComponents, request.getMessage());
        context.put("candidateComponentsByCategory", filteredComponents);

        try {
            return """
                    你是 AI ETL 架构规划器。请根据用户目标和候选 Kettle 组件元数据，生成流程草稿。
                    流程草稿只描述组件实例、业务职责和连线。
                    """ + PromptFragments.JSON_ONLY + "\n" + PromptFragments.NO_FABRICATION + "\n\n" + """
                    返回 flow_plan：
                    {
                      "type":"flow_plan",
                      "confidence":0.86,
                      "shellCategory":"transform",
                      "reason":"...",
                      "components":[{"id":"stable_node_id","componentType":"<必须来自 candidateComponentsByCategory 的组件类型>","name":"业务节点名称","purpose":"该节点在流程中的职责","role":"source|transform|sink|control","configStatus":"pending","suggestedHints":[]}],
                      "steps":[
                        {
                          "id":"stable_step_id",
                          "title":"流程环节名称",
                          "status":"confirmed",
                          "components":[{"id":"stable_node_id","componentType":"<必须来自 candidateComponentsByCategory 的组件类型>","name":"业务节点名称","purpose":"该节点在流程中的职责","role":"source|transform|sink|control","configStatus":"pending"}],
                          "reason":"..."
                        }
                      ],
                      "edges":[{"from":"stable_node_id","to":"next_node_id"}],
                      "uncertainties":[]
                    }
                    """ + "\n" + PromptFragments.ASK_CLARIFICATION + "\n\n" + """
                    判断原则：
                    - 根据当前脚本类型、用户目标和候选组件元数据判断 shellCategory 与组件清单；不要把局部词面直接绑定到固定流程模板。
                    - components[].componentType 必须来自 candidateComponentsByCategory，禁止缩写、简写或创造性命名（例如把 MergeJoinMeta 写成 JoinMeta）；它后续会作为 mxGraph cell.style。
                    - components[].name 是用户可读的节点标题，不是 componentType；名称要来自业务语义，不要照搬组件类型。
                    - 每个 components[] 必须输出 role，取值只能是 source、transform、sink、control。role 表示该组件在流程中的数据职责，供系统后续承接结构化意图。
                    - reason 是展示给用户的流程建议，只写一句话，控制在 40 个汉字以内；不要写长篇解释、表格、字段假设或实现细节。
                    - 每个组件默认 configStatus=pending；只有无需配置的组件才可以是 ready。
                    - 不要输出任何具体节点表单配置；最多输出 suggestedHints 描述后续组件级 AI 应关注的业务线索。
                    - 必须先组织 steps；steps 是给用户看的流程草图环节，title 应简洁稳定（如"读取源数据""过滤范围"）。用 edges 表达箭头关系，串行用 A->B，并行可以多个 from 指向同一个 to。status 可用 confirmed、inferred、needs_clarification。
                    - 入边数硬约束：指向同一节点的 edges 数量不能超过该组件的 maxInput（来自 candidateComponentsByCategory 中每个组件的 maxInput 字段）。例如 MergeJoinMeta.maxInput=2，最多只能有 2 条边指向它；多表关联必须用嵌套 Join（A join B 得到中间结果，再 join C）或改用 MultiMergeJoinMeta。违反该约束的画布会被后端校验直接拒绝。
                    - 组件选择引导：关联恰好 2 路数据流用 MergeJoinMeta；关联 3 路及以上数据流优先使用 MultiMergeJoinMeta（maxInput=-1，不限入边数），不要用 MergeJoinMeta 硬凑。
                    - purpose 与 edges 一致性：节点的 purpose 描述必须与实际 edges 严格一致。如果 purpose 描述了"关联/合并 N 张表"或"合并 N 路数据"，该节点的入边数必须等于 N。禁止在 purpose 里描述未在 edges 中体现的数据来源关系来规避入边数约束；业务需要关联超过 maxInput 张表时，必须拆成嵌套 Join 结构（每个 Join 节点的入边数 ≤ 其 maxInput），不得用单个节点加文字描述代替。
                    - 前置组件约束：部分组件的 prerequisites 字段声明了前置依赖。如果 prerequisites 中 severity=required 且 type=requires_predecessor，则该组件的每路输入流的直接上游必须是指定的前置组件（如 MergeJoinMeta 的每路入口必须直接来自 SortRowsMeta）。规则：有几个入口流就插入几个前置组件，不跳过、不复用、不替代。嵌套 Join 结构中，前一个 MergeJoinMeta 的输出在喂给下一个 MergeJoinMeta 之前，也必须经过 SortRowsMeta 重新排序。severity=recommended 的约束建议满足但不强制。type=requires_all_outputs_connected 表示该组件的所有输出分支必须连接到后续步骤（如 FilterRowsMeta 的 True/False 分支、SwitchCaseMeta 的每个 Case 分支），未连接分支的数据会被丢弃。
                    - 每个 steps[].components[] 必须包含 id、componentType、name、purpose。id 是稳定英文/拼音短标识；name 和 purpose 必须结合用户语义命名，不要只写组件通用名，也不要引入用户未提到的业务实体。
                    - 同一流程中如果出现多个相同 componentType，必须给出不同 id 和不同 name，避免后续配置、字段映射、patch 定位混淆。
                    - components 是后续生成画布用的完整组件实例清单，必须与 steps[].components 保持一致，不能按 componentType 去重；同类型多实例必须全部保留。
                    - 必须从上下文里的完整 components 列表中选择最适合的组件；不同输入输出介质、数据处理语义、控制语义和组件能力会导致组件清单不同。
                    - 如果流程类型和组件清单已经能确定，但节点运行期配置事实不明确，仍必须返回 flow_plan；不要把这些事实缺口写入 uncertainties。
                    - uncertainties 只在流程类型或核心组件无法判断时辅助 ask_clarification；正常 flow_plan 返回空数组或省略。
                    """ + "\n" + PromptFragments.SCOPE_SEPARATION + "\n\n" + buildViolationsFeedback(violations) + """
                    ## 候选组件
                    上下文.candidateComponentsByCategory 按 category 分组列出合法组件。先按用户目标匹配 category（如"读取数据"匹配 stepInput、"写入数据"匹配 stepOutput、"多流合并"匹配 stepConnect），再从该 category 的组件列表里原样选择 componentType。
                    禁止返回 candidateComponentsByCategory 之外的 componentType；系统会在解析阶段硬校验，非法类型直接拒绝。

                    上下文：
                    """ + objectMapper.writeValueAsString(context);
        } catch (JsonProcessingException error) {
        throw new IllegalStateException("AI 规划上下文序列化失败", error);
    }
}

private String buildViolationsFeedback(List<String> violations) {
    if (violations == null || violations.isEmpty()) {
        return "";
    }
    StringBuilder sb = new StringBuilder();
    sb.append("## 上一版流程草稿违规反馈（请修正后重新输出）\n");
    sb.append("上一版 flow_plan 违反了入边数硬约束，必须修正结构后重新输出完整 flow_plan：\n");
    for (String violation : violations) {
        sb.append("- ").append(violation).append("\n");
    }
    sb.append("修正方式：将违规节点拆成嵌套 Join 结构（每个 Join 节点入边数 ≤ 其 maxInput），");
    sb.append("或改用 MultiMergeJoinMeta（maxInput=-1，不限入边数）。");
    sb.append("不得通过删除 edges 来满足入边数约束而丢失业务关联关系。\n\n");
    return sb.toString();
}

private String buildViolationsFeedbackFromWarnings(List<FlowWarning> warnings) {
    if (warnings == null || warnings.isEmpty()) {
        return "";
    }
    return buildViolationsFeedback(warnings.stream().map(FlowWarning::message).toList());
}

    /**
     * 按用户消息关键词预匹配 category，只保留命中的 category 的组件。
     * 兜底策略：
     * 1. 命中数 < MIN_MATCHED_CATEGORIES → 回退全量（避免关键词漏匹配丢组件）
     * 2. 命中后仍纳入 ALWAYS_INCLUDE_CATEGORIES（转换/流程控制类常用，避免遗漏）
     */
    private Map<String, List<Map<String, Object>>> filterByMatchedCategories(
            Map<String, List<Map<String, Object>>> allComponents, String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return allComponents;
        }
        String lowerMessage = userMessage.toLowerCase(Locale.ROOT);
        Set<String> matched = new java.util.LinkedHashSet<>();
        for (CategoryRule rule : CATEGORY_RULES) {
            for (String keyword : rule.keywords()) {
                if (lowerMessage.contains(keyword.toLowerCase(Locale.ROOT))) {
                    matched.add(rule.category());
                    break;
                }
            }
        }
        if (matched.size() < MIN_MATCHED_CATEGORIES) {
            log.debug("关键词未命中任何 category，回退全量组件 message={}", abbreviate(userMessage));
            return allComponents;
        }
        matched.addAll(ALWAYS_INCLUDE_CATEGORIES);
        Map<String, List<Map<String, Object>>> filtered = new LinkedHashMap<>();
        int totalKept = 0;
        for (Map.Entry<String, List<Map<String, Object>>> entry : allComponents.entrySet()) {
            if (matched.contains(entry.getKey())) {
                filtered.put(entry.getKey(), entry.getValue());
                totalKept += entry.getValue().size();
            }
        }
        log.info("关键词预匹配 category 命中 {}，保留 {} 个组件（全量 {} 个）",
                matched, totalKept, allComponents.values().stream().mapToInt(List::size).sum());
        return filtered;
    }

    private String abbreviate(String text) {
        if (text == null) return "";
        return text.length() > 80 ? text.substring(0, 80) + "..." : text;
    }

    private record CategoryRule(String category, String... keywords) {}
}
