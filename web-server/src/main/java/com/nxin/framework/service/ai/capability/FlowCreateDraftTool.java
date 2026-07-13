package com.nxin.framework.service.ai.capability;

import com.nxin.framework.service.ai.AiFlowPlanningService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class FlowCreateDraftTool extends FlowToolSupport {
    @Autowired(required = false)
    private AiFlowPlanningService flowPlanningService;

    @Override
    public AiToolDefinition definition() {
        return new AiToolDefinition(
                "flow.create_draft",
                """
                根据用户自然语言生成全局 ETL 流程草图，输出 flow_plan 事件。
                流程草图描述节点结构、职责、连线和待配置项，不直接生成 mxGraph XML。

                参数：
                - goal：可选。用户要生成的新流程目标摘要，用用户原话或简短描述。不要塞入节点细节。

                边界：只生成流程草图；不创建脚本、不保存画布、不配置节点细节。
                """,
                Map.of("goal", "可选。用户要生成的新流程目标摘要。"),
                AiToolMetadata.of("FLOW", "flow", "CREATE_DRAFT", List.of("GLOBAL_FLOW"), List.of("flow_plan", "ask_clarification"), false, false, 90, List.of("新建、设计、规划全局流程时使用。"))
        );
    }

    @Override
    public boolean supports(AiToolContext context) {
        return shellScope(context) && flowPlanningService != null;
    }

    @Override
    public AiToolResult execute(AiToolContext context, AiToolCall call) {
        if (flowPlanningService == null) {
            return AiToolResult.text("AI 流程规划服务不可用，暂时无法生成流程草稿。");
        }
        return fromResponse(flowPlanningService.plan(context.request(), shellCategory(context)));
    }
}
