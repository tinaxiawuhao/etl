/**
 * ETL Designer — 自动布局 composable (mxGraph 版)
 *
 * 提供画布的自动布局功能，使用 mxGraph 的 mxHierarchicalLayout。
 */
import type { ShallowRef } from 'vue';

/**
 * 画布自动布局
 *
 * @param graphRef - mxGraph 实例引用
 */
export function useGraphLayout(graphRef: ShallowRef<mxGraph | null>) {
  /**
   * 执行层次化自动布局
   * 适用于 ETL 流程图的从左到右布局
   *
   * 协同自定义避障路由（obstacleAvoid）的关键配置：
   * 1. disableEdgeStyle=false：mxHierarchicalLayout 默认会对每条边设置
   *    NOEDGESTYLE=1 禁用路由器（边退化为直线），必须关闭此行为才能让
   *    自定义避障路由在布局后继续生效并绕开无关节点。
   * 2. 增大间距：为避障路由留出足够的绕行通道，减少节点密集时
   *    路由器找不到空闲通道而穿过节点的情况。
   * 3. 布局后清除 NOEDGESTYLE：历史布局可能在旧边上遗留 NOEDGESTYLE=1，
   *    此处统一置为 0 确保所有边都走避障路由。
   */
  function autoLayout() {
    const graph = graphRef.value;
    if (!graph) return;

    const layout = new window.mxHierarchicalLayout(
      graph,
      window.mxConstants.DIRECTION_EAST,
    );
    layout.intraCellSpacing = 60;
    layout.interRankCellSpacing = 140;
    layout.disableEdgeStyle = false;

    graph.getModel().beginUpdate();
    try {
      layout.execute(graph.getDefaultParent());

      const edges = graph.getChildEdges(graph.getDefaultParent());
      graph.setCellStyles(window.mxConstants.STYLE_NOEDGESTYLE, '0', edges);
    } finally {
      graph.getModel().endUpdate();
    }
  }

  return { autoLayout };
}
