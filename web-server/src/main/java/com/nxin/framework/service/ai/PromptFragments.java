package com.nxin.framework.service.ai;

/**
 * Prompt 共享片段，用于消除跨 prompt 重复约束。
 * 独立 prompt（不走 header/footer 的服务）引用这些常量代替内联重复文本。
 */
public final class PromptFragments {
    private PromptFragments() {}

    /** JSON 输出协议：只返回 JSON，不要 Markdown/解释/XML */
    public static final String JSON_ONLY =
            "只返回 JSON，不要 Markdown、解释文字或 XML。";

    /** 不编造约束：禁止编造上下文中没有的信息 */
    public static final String NO_FABRICATION =
            "不要编造上下文中没有的信息：字段、表名、枚举值、节点运行期配置事实；componentType 必须来自候选清单。";

    /** 分层原则：全局 AI 只负责流程推荐，节点配置归节点弹窗 */
    public static final String SCOPE_SEPARATION =
            "全局 AI 只负责流程推荐和画布骨架；节点表单配置由节点级能力基于组件 schema、已确认事实和校验结果逐步生成。" +
            "不要因为缺少节点运行期配置事实就阻断流程输出或输出 ask_clarification。";

    /** ask_clarification 返回格式 */
    public static final String ASK_CLARIFICATION =
            "无法确定时返回 ask_clarification：\n" +
            "{\"type\":\"ask_clarification\",\"question\":\"...\",\"reason\":\"...\",\"memoryType\":\"strategy\",\"options\":[{\"label\":\"...\",\"value\":\"...\"}]}";
}
