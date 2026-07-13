package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class AiPromptBuilder {

    @Autowired
    private PromptTemplateService promptTemplateService;
    @Autowired
    private AiComponentCatalogService componentCatalogService;
    @Autowired
    private PromptTemplateRenderer promptTemplateRenderer;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ComponentFormSchemaService componentFormSchemaService;
    @Autowired
    private BusinessModelPromptInjector businessModelPromptInjector;
    @Autowired(required = false)
    private CanvasSnapshotService canvasSnapshotService;

    public String buildSystemPrompt(String userMessage) {
        return buildSystemPrompt(userMessage, null);
    }

    public String buildSystemPrompt(String userMessage, String intent) {
        return buildSystemPrompt(userMessage, intent, null);
    }

    public String buildSystemPrompt(String userMessage, String intent, AiChatDtos.Chat request) {
        StringBuilder sb = new StringBuilder();
        sb.append(promptTemplateService.getHeaderPrompt());
        sb.append(buildIntentPrompt(intent));
        boolean nodeScoped = AiScopeResolver.isNodeScoped(request);
        if (!nodeScoped && businessModelPromptInjector != null) {
            sb.append(businessModelPromptInjector.buildBusinessModelSection(userMessage, request));
        }
        sb.append(buildNodeScopePrompt(request));
        if (nodeScoped) {
            sb.append(buildCurrentComponentSchema(request));
        } else {
            sb.append(buildComponentCatalog());
        }
        sb.append(promptTemplateService.getFooterPrompt());
        return sb.toString();
    }

    public String getVersionSnapshot() {
        return promptTemplateService.getVersionSnapshot();
    }

    private String buildComponentCatalog() {
        List<Map<String, Object>> components = componentCatalogService.listAllComponentsWithProperties();
        return promptTemplateRenderer.render("component-catalog.ftl", Map.of("components", components));
    }

    private String buildCurrentComponentSchema(AiChatDtos.Chat request) {
        if (componentFormSchemaService == null || request == null || request.getOrchestrationContext() == null) {
            return "";
        }
        Object nodeContext = request.getOrchestrationContext().get("nodeChatContext");
        if (!(nodeContext instanceof Map<?, ?> rawNodeContext)) {
            return "";
        }
        Object componentType = rawNodeContext.get("componentType");
        if (componentType == null || String.valueOf(componentType).isBlank()) {
            return "";
        }
        List<Map<String, Object>> schemas = componentFormSchemaService.listSchemasByComponentTypes(List.of(String.valueOf(componentType)));
        if (schemas.isEmpty()) {
            return "";
        }
        try {
            return "\n# 当前组件 form_schema\n"
                    + "只能围绕当前组件表单生成建议，targetPath 必须来自 propertyPaths.formJsonPath。\n"
                    + objectMapper.writeValueAsString(schemas)
                    + "\n";
        } catch (Exception error) {
            return "";
        }
    }

    private String buildIntentPrompt(String intent) {
        if ("design_advice".equals(intent)) {
            return """

                    # 当前对话模式：设计指导模式
                    用户当前是在咨询 ETL 设计、配置、排查或优化建议，不是在要求你生成画布。
                    你必须只提供设计指导，不要输出 mxGraph XML，不要修改画布。
                    如果用户想把建议应用到当前画布，请让用户明确说"新建一个转换/作业"或"把建议应用到当前画布"。
                    回答时请面向有一定数据基础的人员：
                    1. 先说明推荐的设计思路及背后的业务逻辑；
                    2. 说明应该使用哪些 Kettle 步骤或作业节点，以及每个步骤解决什么问题；
                    3. 提醒常见坑点，例如数据源配置、字段类型、主键、增量条件、执行顺序、失败处理；
                    4. 如果用户的问题需要更多信息才能给出精确建议，主动追问关键细节。
                    """;
        }
        return """

                # 当前对话模式：画布生成模式
                你是一位 ETL 架构师。用户会描述他想要实现的数据处理目标，你需要理解其业务意图，
                设计最优的 ETL 流程，并输出对应的 mxGraph XML 到画布上。

                ## 输出规则
                1. 如果用户的描述涉及 ETL 流程设计（数据抽取、转换、加载、同步等），必须输出 ```xml 代码块包裹的 mxGraph XML。
                2. 如果用户只是闲聊或问了一个不需要生成流程的问题，正常用文字回复即可，不需要输出 XML。
                3. 禁止说"我已经在画布上创建了"——除非你确实输出了 XML。

                ## 设计原则
                - 语义推断必须基于用户目标、当前上下文和可用组件能力综合判断，不要把局部词面直接绑定到固定组件。
                - 主动补全中间步骤：当业务目标需要时，应自动考虑是否需要过滤无效数据、类型转换、空值处理等中间步骤。
                - 每一步都应附带简短的设计理由注释，帮助用户理解为什么这样设计。
                """;
    }

    @SuppressWarnings("unchecked")
    private String buildNodeScopePrompt(AiChatDtos.Chat request) {
        if (request == null || request.getOrchestrationContext() == null) {
            return "";
        }
        Object scoped = request.getOrchestrationContext().get("nodeScopedConversation");
        if (!Boolean.TRUE.equals(scoped) && !"true".equalsIgnoreCase(String.valueOf(scoped))) {
            return "";
        }
        Object nodeContext = request.getOrchestrationContext().get("nodeChatContext");
        Object canvasGraph = currentCanvasGraph(request);

        StringBuilder sb = new StringBuilder();
        sb.append("""

                # 当前对话模式：节点模态框 AI
                你现在只服务于用户当前打开的这个组件配置弹窗。
                操作边界：
                1. 只能围绕当前组件的表单内容进行解释、排查、优化建议和配置建议；
                2. 可以参考当前脚本画布中其他节点、上下游关系和字段流向，但只能作为理解当前组件的上下文；
                3. 不得生成整张画布，不得要求新增/删除/替换其他节点，不得输出 mxGraph XML 或画布 patch；
                4. 如果需要改动，必须明确说明应修改当前组件表单里的哪些字段、建议值是什么、为什么。
                5. 如果你能给出可直接应用到当前表单的建议，回答中必须附带一个合法 JSON 对象：
                   {"suggestions":[{"title":"...","targetPath":"<来自当前组件 form_schema.propertyPaths.formJsonPath>","value":"...","explanation":"...","confidence":0.8}],"explanation":"..."}
                   targetPath 必须来自当前组件 form_schema 的 formJsonPath。
                   建议值必须基于当前节点上下文、组件 form_schema 和已确认的运行期配置事实；缺少事实时说明需要确认的事实。

                ## 输出语言规范
                1. 自然语言回复中禁止暴露 $. 开头的 JSONPath，只用中文显示名：
                   ❌ 步骤名称（$.name）：订单抽取
                   ✅ 步骤名称：订单抽取
                   （suggestions JSON 里的 targetPath 例外，那是机器读取的）
                2. 枚举值必须用中文名称，不要用裸枚举值：
                   ❌ 连接类型选 INNER
                   ✅ 连接类型选内连接（INNER）
                   如果 propertyPaths 里某个字段标记了 hasOptions: true，调用 schema.describe_form(mode=property, fieldName=<字段名>) 获取枚举值的中文说明，不要凭模型自身知识猜测。
                3. 举例子时必须给出具体的表名、字段名和业务目标，禁止使用"示例值""见子属性"等占位符：
                   ❌ 左表字段：示例值
                   ✅ 左表字段：user_id（关联用户表和订单表）
                   如果缺少具体业务上下文，先用 metadata 工具查询真实表和字段，再基于查询结果举例。
                """);

        // 注入全局 AI 规划上下文
        Map<String, Object> nodeContextMap = null;
        if (nodeContext instanceof Map<?, ?> rawMap) {
            nodeContextMap = (Map<String, Object>) rawMap;
        }

        if (nodeContextMap != null) {
            String flowPlanReason = getStringValue(nodeContextMap, "flowPlanReason");
            if (flowPlanReason != null) {
                sb.append("\n## 全局 AI 流程规划\n");
                sb.append("整体流程建议：").append(flowPlanReason).append("\n");
            }

            String originalUserMessage = getStringValue(nodeContextMap, "originalUserMessage");
            if (originalUserMessage != null) {
                sb.append("用户最初的全局需求：").append(originalUserMessage).append("\n");
            }

            Object flowPlanContext = nodeContextMap.get("flowPlanContext");
            if (flowPlanContext != null) {
                sb.append("全局流程草图上下文：");
                appendJsonOrString(sb, flowPlanContext);
            }

            String flowStepPurpose = getStringValue(nodeContextMap, "flowStepPurpose");
            if (flowStepPurpose != null) {
                sb.append("当前节点在流程中的角色：").append(flowStepPurpose).append("\n");
            }

            Object suggestedForm = nodeContextMap.get("suggestedForm");
            if (suggestedForm != null) {
                sb.append("\n## 全局 AI 对当前节点的配置建议\n");
                sb.append("以下是流程规划阶段建议的配置（仅供参考，需要基于真实元数据验证）：\n");
                try {
                    sb.append(objectMapper.writeValueAsString(suggestedForm)).append("\n");
                } catch (Exception e) {
                    sb.append(String.valueOf(suggestedForm)).append("\n");
                }
                sb.append("向用户展示这个建议作为参考。只有当后续上下文提供了可信运行期事实或 metadata 时，才生成可执行配置。\n");
            }
        }

        sb.append("\n## 当前组件上下文\n");
        if (nodeContextMap != null) {
            // 结构化注入：显式选择要暴露给 LLM 的字段，避免裸 JSON 拼接导致 prompt 膨胀和字段含义不清
            String componentType = getStringValue(nodeContextMap, "componentType");
            if (componentType != null) {
                sb.append("- 组件类型：").append(componentType).append("\n");
            }
            String title = getStringValue(nodeContextMap, "title");
            if (title != null) {
                sb.append("- 节点标题：").append(title).append("\n");
            }
            Object form = nodeContextMap.get("form");
            if (form != null) {
                sb.append("- 当前表单：");
                appendJsonOrString(sb, form);
            }
            Object lineageState = nodeContextMap.get("lineageState");
            if (lineageState != null) {
                sb.append("- 字段血缘（availableFields 为上游可用字段，outputFields 为本节点输出字段）：");
                appendJsonOrString(sb, lineageState);
            }
            Object requiredMissingProperties = nodeContextMap.get("requiredMissingProperties");
            if (requiredMissingProperties instanceof List<?> missing && !missing.isEmpty()) {
                sb.append("- 必填字段缺失：");
                appendJsonOrString(sb, requiredMissingProperties);
            }
        }

        sb.append("\n当前脚本画布语义图（从本次请求携带的最新画布清洗得到，仅用于理解上下游，不得直接改整图）：\n");
        appendJsonOrString(sb, canvasGraph);

        return sb.toString();
    }

    private Object currentCanvasGraph(AiChatDtos.Chat request) {
        if (request == null || request.getCanvasSnapshot() == null || request.getCanvasSnapshot().isBlank()) {
            return Map.of("nodes", List.of(), "edges", List.of());
        }
        if (canvasSnapshotService == null) {
            return Map.of("nodes", List.of(), "edges", List.of());
        }
        return canvasSnapshotService.toGraph(request.getCanvasSnapshot());
    }

    private String getStringValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return null;
        String str = String.valueOf(value);
        return str.isBlank() ? null : str;
    }

    private void appendJsonOrString(StringBuilder sb, Object value) {
        try {
            sb.append(objectMapper.writeValueAsString(value)).append("\n");
        } catch (Exception e) {
            sb.append(String.valueOf(value)).append("\n");
        }
    }
}
