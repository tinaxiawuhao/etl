/**
 * ETL Designer — 画布核心 composable (mxGraph 版)
 *
 * 负责初始化 mxGraph 实例、注册步骤样式、配置交互插件。
 * mxGraph 通过 CDN (mxClient.min.js) 在 index.html 中引入，
 * 所有 mx* 类挂载在 window 全局对象上。
 */
import type { Ref } from 'vue';
import { onMounted, onBeforeUnmount, ref, shallowRef } from 'vue';
import { toolbarConfig } from '../toolbar-config';

// ─── 样式常量 ─────────────────────────────────────────────────────────────────

/** ETL 步骤节点的统一尺寸 */
export const STEP_ICON_SIZE = 45;
export const STEP_FONT_SIZE = 12;

/** 支持错误输出端口的组件类型 */
export const HAS_ERROR_PORT_COMP_ARRAY = [
  'TableOutputMeta', 'InsertUpdateMeta', 'UpdateMeta', 'DeleteMeta',
  'DatabaseLookupMeta', 'DatabaseJoinMeta', 'JsonInputMeta',
  'ElasticSearchBulkMeta', 'JavaScriptMeta', 'UserDefinedJavaClassMeta',
  'ExecSQLMeta', 'RestMeta', 'MailMeta', 'FieldSplitterMeta',
  'StringCutMeta', 'ReplaceStringMeta', 'SetValueFieldMeta',
];

/** 支持条件分支输出的组件类型（当前为空，SwitchCaseMeta 已移除） */
export const HAS_CASE_COMP_ARRAY: string[] = [];

/** mxGraph 原型配置是否已初始化（全局只需设置一次） */
let mxPrototypeConfigured = false;

// ─── composable ───────────────────────────────────────────────────────────────

/**
 * 初始化并管理 mxGraph 画布实例
 *
 * @param containerRef - 画布容器的 DOM 引用
 * @param outlineRef  - 缩略图导航容器的 DOM 引用（可选）
 */
export function useGraphCanvas(
  containerRef: Ref<HTMLElement | null>,
  outlineRef?: Ref<HTMLElement | null>,
) {
  const graph = shallowRef<mxGraph | null>(null);
  const undoManager = shallowRef<mxUndoManager | null>(null);
  const outline = shallowRef<mxOutline | null>(null);
  const isReady = ref(false);

  /**
   * 注册所有 ETL 步骤类型的命名样式
   * 对应旧框架 CanvasCom.vue _putVertexStyle() + mounted 中循环注册 toolbar 的逻辑
   */
  function registerStepStyles(g: mxGraph) {
    const stylesheet = g.getStylesheet();
    const categories: Record<string, import('../types').ToolbarItem[]> = {
      ...toolbarConfig.transform,
      ...toolbarConfig.job,
    };

    for (const items of Object.values(categories)) {
      for (const item of items) {
        const style: Record<string, any> = {
          [window.mxConstants.STYLE_SHAPE]: window.mxConstants.SHAPE_LABEL,
          [window.mxConstants.STYLE_PERIMETER]: window.mxPerimeter.RectanglePerimeter,
          [window.mxConstants.STYLE_STROKECOLOR]: '#00897C',
          [window.mxConstants.STYLE_FILLCOLOR]: '#FFFFFF',
          [window.mxConstants.STYLE_FONTCOLOR]: '#333333',
          [window.mxConstants.STYLE_FONTSIZE]: STEP_FONT_SIZE,
          [window.mxConstants.STYLE_ALIGN]: window.mxConstants.ALIGN_CENTER,
          [window.mxConstants.STYLE_VERTICAL_ALIGN]: window.mxConstants.ALIGN_TOP,
          [window.mxConstants.STYLE_IMAGE_ALIGN]: window.mxConstants.ALIGN_CENTER,
          [window.mxConstants.STYLE_IMAGE_WIDTH]: STEP_ICON_SIZE,
          [window.mxConstants.STYLE_IMAGE_HEIGHT]: STEP_ICON_SIZE,
          [window.mxConstants.STYLE_IMAGE]: item.icon,
          [window.mxConstants.STYLE_SPACING_TOP]: STEP_ICON_SIZE + 2,
          [window.mxConstants.STYLE_SPACING]: 4,
          [window.mxConstants.STYLE_ROUNDED]: true,
        };
        stylesheet.putCellStyle(item.type, style);
      }
    }
  }

  /**
   * 设置 mxGraph 全局原型配置（仅执行一次）
   * 对应旧框架 CanvasCom.vue mounted 中的原型配置
   */
  function configureMxPrototypes() {
    if (mxPrototypeConfigured) return;
    mxPrototypeConfigured = true;

    const mx = window as any;

    // 选择样式
    mx.mxConstants.VERTEX_SELECTION_COLOR = '#1976D2';
    mx.mxConstants.EDGE_SELECTION_COLOR = '#1976D2';
    mx.mxConstants.VERTEX_SELECTION_STROKEWIDTH = '2';
    mx.mxConstants.EDGE_SELECTION_STROKEWIDTH = '2';
    mx.mxConstants.HANDLE_FILLCOLOR = '#1976D2';
    mx.mxConstants.HANDLE_STROKECOLOR = '#1976D2';
    mx.mxConstants.VERTEX_SELECTION_DASHED = false;
    mx.mxConstants.EDGE_SELECTION_DASHED = false;

    // 连接处理器
    mx.mxConnectionHandler.prototype.movePreviewAway = false;
    mx.mxConnectionHandler.prototype.waypointsEnabled = false;
    mx.mxConnectionHandler.prototype.connectImage = new mx.mxImage(
      '/mxgraph/images/connector.gif', 16, 16,
    );

    // 拖拽时按下 Alt 键不显示导航线
    mx.mxGuide.prototype.isEnabledForEvent = function (evt: any) {
      return !mx.mxEvent.isAltDown(evt);
    };

    // 边缘处理器
    mx.mxEdgeHandler.prototype.snapToTerminals = true;
    mx.mxGraph.prototype.resetEdgesOnConnect = false;

    // 拖动处理器启用参考线
    mx.mxGraphHandler.prototype.guidesEnabled = true;
  }

  /**
   * 注册"避障曼哈顿路由"边样式。
   *
   * mxGraph 内置的所有路由器（含 OrthConnector）只按源/目标方位选固定折线，
   * 不会检测路径上是否存在其它顶点，因此 A、C 间存在无关的 B 时连线会
   * 直接穿过 B。本路由器在生成正交折线时收集画布上除源/目标外的所有
   * 顶点作为障碍物：先尝试直接 Z 型路径，若任一线段穿过障碍物，则在
   * 障碍物上方/下方（水平排列）或左侧/右侧（垂直排列）寻找空闲通道绕行。
   */
  function setupObstacleAvoidingEdgeStyle() {
    const mx = window as any;
    if ((mx as any).__obstacleAvoidRegistered) return;
    (mx as any).__obstacleAvoidRegistered = true;

    const MARGIN = 24;

    interface AvoidRect {
      left: number; right: number; top: number; bottom: number;
      cx: number; cy: number;
    }
    const toRect = (s: any): AvoidRect | null => {
      if (!s) return null;
      return {
        left: s.x, right: s.x + s.width,
        top: s.y, bottom: s.y + s.height,
        cx: s.x + s.width / 2, cy: s.y + s.height / 2,
      };
    };

    const segHits = (
      x1: number, y1: number, x2: number, y2: number, r: AvoidRect, m: number,
    ): boolean => {
      if (y1 === y2) {
        const y = y1;
        const xmin = Math.min(x1, x2), xmax = Math.max(x1, x2);
        return y > r.top - m && y < r.bottom + m && xmax > r.left - m && xmin < r.right + m;
      }
      const x = x1;
      const ymin = Math.min(y1, y2), ymax = Math.max(y1, y2);
      return x > r.left - m && x < r.right + m && ymax > r.top - m && ymin < r.bottom + m;
    };

    const pathBlocked = (pts: number[][], obs: AvoidRect[]): boolean => {
      for (let i = 0; i < pts.length - 1; i++) {
        const a = pts[i]!;
        const b = pts[i + 1]!;
        for (const o of obs) {
          if (segHits(a[0]!, a[1]!, b[0]!, b[1]!, o, MARGIN)) {
            return true;
          }
        }
      }
      return false;
    };

    const findFreeY = (
      obs: AvoidRect[], xStart: number, xEnd: number, preferY: number,
    ): number => {
      const cands: number[] = [];
      for (const o of obs) {
        cands.push(o.top - MARGIN);
        cands.push(o.bottom + MARGIN);
      }
      cands.sort((a, b) => Math.abs(a - preferY) - Math.abs(b - preferY));
      const xmin = Math.min(xStart, xEnd), xmax = Math.max(xStart, xEnd);
      for (const y of cands) {
        const blocked = obs.some(
          (o) => y > o.top - 1 && y < o.bottom + 1 &&
            xmax > o.left - MARGIN && xmin < o.right + MARGIN,
        );
        if (!blocked) return y;
      }
      return preferY;
    };

    const findFreeX = (
      obs: AvoidRect[], yStart: number, yEnd: number, preferX: number,
    ): number => {
      const cands: number[] = [];
      for (const o of obs) {
        cands.push(o.left - MARGIN);
        cands.push(o.right + MARGIN);
      }
      cands.sort((a, b) => Math.abs(a - preferX) - Math.abs(b - preferX));
      const ymin = Math.min(yStart, yEnd), ymax = Math.max(yStart, yEnd);
      for (const x of cands) {
        const blocked = obs.some(
          (o) => x > o.left - 1 && x < o.right + 1 &&
            ymax > o.top - MARGIN && ymin < o.bottom + MARGIN,
        );
        if (!blocked) return x;
      }
      return preferX;
    };

    mx.mxEdgeStyle.ObstacleAvoid = function (
      state: any, sourceState: any, targetState: any, _points: any, result: any,
    ) {
      const graph = state.view.graph;
      const src = toRect(sourceState);
      const tgt = toRect(targetState);

      if (!src || !tgt) {
        const ap = state.absolutePoints;
        if (ap && ap.length) {
          result.push(new mx.mxPoint(ap[0].x, ap[0].y));
          result.push(new mx.mxPoint(ap[ap.length - 1].x, ap[ap.length - 1].y));
        }
        return;
      }

      const parent = graph.getDefaultParent();
      const vertices = graph.getChildVertices(parent);
      const obs: AvoidRect[] = [];
      for (const v of vertices) {
        if (v === sourceState.cell || v === targetState.cell) continue;
        const r = toRect(graph.getView().getState(v));
        if (r) obs.push(r);
      }

      const dx = Math.abs(tgt.cx - src.cx);
      const dy = Math.abs(tgt.cy - src.cy);
      const pushPts = (pts: number[][]) => {
        for (const p of pts) result.push(new mx.mxPoint(p[0], p[1]));
      };

      if (dx >= dy) {
        const left = src.cx <= tgt.cx;
        const ex = left ? src.right : src.left;
        const ey = src.cy;
        const tx = left ? tgt.left : tgt.right;
        const ty = tgt.cy;
        const midX = (ex + tx) / 2;

        const direct: number[][] = [[ex, ey], [midX, ey], [midX, ty], [tx, ty]];
        if (!pathBlocked(direct, obs)) {
          pushPts(direct);
          return;
        }

        const freeY = findFreeY(obs, ex, tx, (ey + ty) / 2);
        const off1 = left ? MARGIN : -MARGIN;
        const off2 = left ? -MARGIN : MARGIN;
        pushPts([
          [ex, ey], [ex + off1, ey], [ex + off1, freeY],
          [tx + off2, freeY], [tx + off2, ty], [tx, ty],
        ]);
      } else {
        const top = src.cy <= tgt.cy;
        const ex = src.cx;
        const ey = top ? src.bottom : src.top;
        const tx = tgt.cx;
        const ty = top ? tgt.top : tgt.bottom;
        const midY = (ey + ty) / 2;

        const direct: number[][] = [[ex, ey], [ex, midY], [tx, midY], [tx, ty]];
        if (!pathBlocked(direct, obs)) {
          pushPts(direct);
          return;
        }

        const freeX = findFreeX(obs, ey, ty, (ex + tx) / 2);
        const off1 = top ? MARGIN : -MARGIN;
        const off2 = top ? -MARGIN : MARGIN;
        pushPts([
          [ex, ey], [ex, ey + off1], [freeX, ey + off1],
          [freeX, ty + off2], [tx, ty + off2], [tx, ty],
        ]);
      }
    };

    mx.mxStyleRegistry.putValue('obstacleAvoid', mx.mxEdgeStyle.ObstacleAvoid);
  }

  /**
   * 初始化 mxGraph 实例和所有插件
   */
  function initGraph() {
    const container = containerRef.value;
    if (!container) return;

    // 全局原型配置（仅首次）
    configureMxPrototypes();

    // 禁用右键菜单
    window.mxEvent.disableContextMenu(container);

    // 创建 Graph 实例
    const g = new window.mxGraph(container);

    // ── 基础配置（对应旧框架 CanvasCom.vue _setDefaultConfig） ──
    g.setConnectable(true);
    g.setMultigraph(false);
    g.setCellsResizable(false);
    g.setAllowDanglingEdges(false);
    g.setDisconnectOnMove(false);
    g.setHtmlLabels(true);
    g.setPanning(true);
    g.setCellsBendable(false);
    g.keepEdgesInBackground = true;
    g.edgeLabelsMovable = false;
    g.centerZoom = false;
    g.autoscroll = true;

    // 自定义 convertValueToString：显示 title 属性作为标签
    g.convertValueToString = (cell: mxCell) => {
      if (cell.edge) {
        return cell.value ?? '';
      }
      if (cell.vertex) {
        return cell.getAttribute('title') ?? '';
      }
      return cell.value ?? '';
    };

    // 框选（Rubberband）
    new window.mxRubberband(g);

    // ── 注册步骤样式 ──
    registerStepStyles(g);

    // ── 注册并启用避障曼哈顿路由 ──
    // mxGraph 内置路由器无避障能力，这里注册自定义路由函数
    setupObstacleAvoidingEdgeStyle();

    // ── 默认边样式（对应旧框架 _setDefaultEdgeStyle） ──
    const edgeStyle = g.getStylesheet().getDefaultEdgeStyle();
    Object.assign(edgeStyle, {
      [window.mxConstants.STYLE_ROUNDED]: true,
      [window.mxConstants.STYLE_STROKEWIDTH]: '2',
      [window.mxConstants.STYLE_STROKECOLOR]: '#333333',
      [window.mxConstants.STYLE_EDGE]: 'obstacleAvoid',
      [window.mxConstants.STYLE_FONTCOLOR]: '#333333',
    });

    // ── insertEdge 覆写（对应旧框架 CanvasCom.vue 1249-1252 行） ──
    // 确保 connectionHandler 使用标准 insertEdge 方法创建边
    (g.connectionHandler as any).insertEdge = function (
      parent: any, id: any, value: any, source: any, target: any, style: any,
    ) {
      return g.insertEdge(parent, id, value, source, target, style);
    };

    // ── 并行数标签显示（对应旧框架 redrawShape 覆写） ──
    setupParallelLabel(g);

    // ── 撤销/重做 ──
    const um = new window.mxUndoManager();
    const undoListener = (_sender: any, evt: any) => {
      um.undoableEditHappened(evt.getProperty('edit'));
    };
    g.getModel().addListener(window.mxEvent.UNDO, undoListener);
    g.getView().addListener(window.mxEvent.UNDO, undoListener);

    // ── 缩略图导航 ──
    if (outlineRef?.value) {
      outline.value = new window.mxOutline(g, outlineRef.value);
    }

    // ── 阻止 mxGraph 根据内容动态设置 SVG 的 min-width/min-height ──
    // mxGraph 在每次 validate() 时会根据 graphBounds 设置 SVG 的 min-width/min-height，
    // 导致画布随内容动态缩放。这里覆写 validate，在原方法执行后强制重置所有 SVG。
    const view = g.getView();
    const originalValidate = view.validate.bind(view);
    (view as any).validate = function (...args: any[]) {
      originalValidate(...args);
      const svgs = container.querySelectorAll('svg');
      for (const svg of svgs) {
        (svg as HTMLElement).style.minWidth = '0px';
        (svg as HTMLElement).style.minHeight = '0px';
      }
    };

    graph.value = g;
    undoManager.value = um;
    isReady.value = true;
  }

  /**
   * 覆写 cellRenderer.redrawShape，在步骤图标旁显示并行数 (x2, x3...)
   * 对应旧框架 CanvasCom.vue 1314-1338 行
   */
  function setupParallelLabel(g: mxGraph) {
    const renderer = (g as any).cellRenderer;
    const originalRedrawShape = renderer.redrawShape;

    renderer.redrawShape = function (state: any, _force: any, _rendering: any) {
      const formStr = state.cell.getAttribute('form');
      // 销毁旧的第二标签
      if (state.secondLabel) {
        state.secondLabel.destroy();
        state.secondLabel = null;
      }
      if (formStr) {
        try {
          const form = JSON.parse(formStr);
          const parallel = form.parallel || 1;
          const mx = window as any;
          const MxRectangle = mx.mxRectangle;
          if (parallel > 1) {
            const MxText = mx.mxText;
            state.secondLabel = new MxText(
              parallel,
              new MxRectangle(),
              mx.mxConstants.ALIGN_LEFT,
              mx.mxConstants.ALIGN_BOTTOM,
            );
            state.secondLabel.color = 'black';
            (g as any).cellRenderer.initializeLabel(state, state.secondLabel);
          }
          if (state.secondLabel != null) {
            const bounds = new MxRectangle(state.x + 45, state.y, 35, 0);
            state.secondLabel.state = state;
            state.secondLabel.value = `x${parallel}`;
            state.secondLabel.bounds = bounds;
            state.secondLabel.redraw();
          }
        } catch {
          // form JSON 解析失败，忽略
        }
      }
      return originalRedrawShape.apply(this, arguments);
    };
  }

  /** 销毁画布，释放资源 */
  function destroyGraph() {
    outline.value?.destroy();
    graph.value?.destroy();
    graph.value = null;
    undoManager.value = null;
    outline.value = null;
    isReady.value = false;
  }

  onMounted(() => {
    initGraph();
  });

  onBeforeUnmount(() => {
    destroyGraph();
  });

  return {
    graph,
    undoManager,
    outline,
    isReady,
    initGraph,
    destroyGraph,
  };
}
