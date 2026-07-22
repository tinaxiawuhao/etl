<script lang="ts" setup>
import type { ShellContext, StepNode } from './types';
import type { CanvasPatchCommand, CanvasPatchOperation, FlowPlanWarning } from '../ai-chat/types';

import type { ShellPublish } from '#/api/shell';

/**
 * ETL Designer — 主画布页面 (mxGraph 版)
 *
 * 集成 mxGraph 画布、组件面板、步骤编辑对话框。
 * mxGraph 通过 CDN (mxClient.min.js) 引入，所有 mx* 类在 window 全局对象上。
 *
 * 核心交互：
 * 1. 从左侧 ComponentPanel 拖拽组件到画布
 * 2. 点击节点打开编辑对话框
 * 3. 节点间连线 + 环路检测
 * 4. 工具栏：运行/停止、缩放、保存
 * 5. 快捷键：Ctrl+Z/Y/S/A/C/V/X、Delete/Backspace
 */
import { computed, nextTick, onBeforeUnmount, provide, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { LineChart } from 'echarts/charts';
import {
  DatasetComponent,
  DataZoomComponent,
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
} from 'echarts/components';
import * as echarts from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';
import {
  ElButton,
  ElButtonGroup,
  ElDialog,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElScrollbar,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
  ElTag,
} from 'element-plus';

import {
  executeShellApi,
  fetchShellPublishContentApi,
  fetchShellPublishesApi,
  publishShellApi,
  saveShellContentApi,
  stopShellApi,
} from '#/api/shell';
import { formatDateTime } from '#/utils/date';

import ComponentDialog from './ComponentDialog.vue';
import ComponentPanel from './ComponentPanel.vue';
import { useAiChat } from '#/components/ai-chat';
import AiCanvasChatButton from '#/components/ai-chat/AiCanvasChatButton.vue';
import { collectVertexBounds, resolveCellPosition } from './cellLayout';
import {
  generateNodeName,
  getClipboard,
  HAS_CASE_COMP_ARRAY,
  HAS_ERROR_PORT_COMP_ARRAY,
  remapClipboardReferences,
  rebuildNodeNameCounters,
  removeNodeName,
  setClipboard,
  useGraphCanvas,
  useGraphSerialize,
  useStomp,
} from './composables';
import { collectNextSteps, collectPreviousStepsForStep } from './graphSteps';
import {
  createJobHopLabel,
  readJobHopCondition,
  readJobParallel,
} from './jobHopLabel';
import { gunzipBase64 } from './utils/gzip';

const props = withDefaults(defineProps<Props>(), { initialContent: '' });

const router = useRouter();

echarts.use([
  LineChart,
  DatasetComponent,
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
  DataZoomComponent,
  CanvasRenderer,
]);

// ─── Props ────────────────────────────────────────────────────────────────────

interface Props {
  shell: {
    /** '1' = Job, '2' = Transform */
    category: string;
    id?: number;
    name?: string;
    parentId?: number;
    projectId?: number;
    version?: number;
  };
  initialContent?: string;
}

// ─── Refs & State ─────────────────────────────────────────────────────────────

const graphContainer = ref<HTMLElement | null>(null);
const outlineContainer = ref<HTMLElement | null>(null);
const componentDialog = ref<InstanceType<typeof ComponentDialog> | null>(null);
const logScrollbar = ref<InstanceType<typeof ElScrollbar> | null>(null);

const executing = ref(false);
const logContent = ref('');
const activeTab = ref('log');
const stepsData = ref<any[]>([]);
const snapShotData = ref<any[]>([]);
const chartInstances: echarts.ECharts[] = [];

// ─── 底部面板收缩/拖拽 ──────────────────────────────────────────────────────────
const panelVisible = ref(false);
const panelHeight = ref(300);
let isDragging = false;
let dragStartY = 0;
let dragStartHeight = 0;

// ─── 发布与历史 ────────────────────────────────────────────────────────────────
const historyDialogVisible = ref(false);
const historyList = ref<ShellPublish[]>([]);
const historyTotal = ref(0);
const historyPage = ref(1);
const historyPageSize = ref(10);
const historyLoading = ref(false);
const saving = ref(false);
const publishing = ref(false);

function togglePanel() {
  panelVisible.value = !panelVisible.value;
  if (panelVisible.value && activeTab.value === 'charts') {
    nextTick(() => renderCharts());
  }
}

function onDragStart(e: MouseEvent) {
  e.preventDefault();
  isDragging = true;
  dragStartY = e.clientY;
  dragStartHeight = panelHeight.value;
  document.addEventListener('mousemove', onDragMove);
  document.addEventListener('mouseup', onDragEnd);
  document.body.style.cursor = 'ns-resize';
  document.body.style.userSelect = 'none';
}

function onDragMove(e: MouseEvent) {
  if (!isDragging) return;
  const delta = dragStartY - e.clientY; // 向上拖 = 增大高度
  panelHeight.value = Math.max(120, Math.min(600, dragStartHeight + delta));
}

function onDragEnd() {
  isDragging = false;
  document.removeEventListener('mousemove', onDragMove);
  document.removeEventListener('mouseup', onDragEnd);
  document.body.style.cursor = '';
  document.body.style.userSelect = '';
  // 拖拽结束后如果当前是图表 tab，重新渲染图表
  if (activeTab.value === 'charts') {
    nextTick(() => renderCharts());
  }
}

const abortController = ref<AbortController | null>(null);
let currentUuid = '';
let contentLoaded = false;
let wsUnsubscribe: (() => void) | null = null;

// ─── 执行超时看门狗（防止 executing 状态永远卡住） ─────────────────────────────
const EXECUTE_TIMEOUT_MS = 30 * 60 * 1000; // 30 分钟
let executeTimer: ReturnType<typeof setTimeout> | null = null;

function startExecuteWatchdog() {
  stopExecuteWatchdog();
  executeTimer = setTimeout(() => {
    if (executing.value) {
      appendLog('执行超时，自动重置状态');
      executing.value = false;
      wsUnsubscribe?.();
      wsUnsubscribe = null;
    }
  }, EXECUTE_TIMEOUT_MS);
}

function stopExecuteWatchdog() {
  if (executeTimer !== null) {
    clearTimeout(executeTimer);
    executeTimer = null;
  }
}

// ─── Computed ─────────────────────────────────────────────────────────────────

const shellContext = computed<ShellContext>(() => ({
  category: props.shell.category,
  id: props.shell.id,
  parentId: props.shell.parentId,
  projectId: props.shell.projectId,
}));

// ─── Composables ──────────────────────────────────────────────────────────────

const { graph, undoManager, isReady } = useGraphCanvas(
  graphContainer,
  outlineContainer,
);
const { exportToCompressedXml, exportToXml, importFromCompressedXml, importFromXml } =
  useGraphSerialize(graph);
const { subscribe } = useStomp();

// 提供 graph 给子组件（ComponentPanel、ComponentDialog）
provide('etl-graph', graph);
provide('etl-export-compressed-xml', exportToCompressedXml);
provide('etl-export-xml', exportToXml);

// ─── AI 助手集成 ────────────────────────────────────────────────────────────

const {
  activateShell,
  registerCanvas,
  syncCanvasSavedVersion,
  unregisterCanvas,
} = useAiChat();

const shellVersion = ref(props.shell.version ?? 0);
watch(
  () => props.shell.version,
  (version) => {
    if (version != null) shellVersion.value = version;
  },
  { immediate: true },
);
const canvasInstanceId = Symbol(`etl-canvas-${props.shell.id ?? 'new'}`);
if (props.shell.id) {
  registerCanvas({
    applyPatch(command: CanvasPatchCommand) {
      applyAiCanvasPatch(command);
      rebuildNodeNameCounters(graph.value!);
      if (props.shell.category === '1') {
        refreshAllJobHopLabels(graph.value!);
      }
    },
    applyXml(xml: string) {
      importFromXml(xml);
      rebuildNodeNameCounters(graph.value!);
      if (props.shell.category === '1') {
        refreshAllJobHopLabels(graph.value!);
      }
    },
    applyWarnings(warnings: FlowPlanWarning[]) {
      applyCellWarnings(warnings);
    },
    exportCompressedXml: exportToCompressedXml,
    instanceId: canvasInstanceId,
    isReady,
    shellId: props.shell.id,
    version: shellVersion,
  });
  void activateShell(props.shell.id).catch(() => {
    // AI 会话激活失败不阻塞画布加载，节点 AI 会在用户操作时按需重试
  });
}

function applyAiCanvasPatch(command: CanvasPatchCommand) {
  const g = graph.value;
  if (!g) return;
  const model = g.getModel();
  model.beginUpdate();
  try {
    for (const patch of command.patches) {
      applyPatchOperation(g, patch);
    }
  } finally {
    model.endUpdate();
  }
  g.refresh();
}

function applyCellWarnings(warnings: FlowPlanWarning[]) {
  const g = graph.value;
  if (!g || !warnings.length) return;
  for (const warning of warnings) {
    if (!warning.nodeId || !warning.message) continue;
    const cell = g.getModel().getCell(warning.nodeId);
    if (cell) {
      (g as any).setCellWarning(cell, warning.message);
    }
  }
}

function applyPatchOperation(g: mxGraph, patch: CanvasPatchOperation) {
  switch (patch.op) {
    case 'update_form':
      updateCellForm(g, patch);
      break;
    case 'append_array_item':
      appendCellFormArrayItem(g, patch);
      break;
    case 'replace_array':
      replaceCellFormArray(g, patch);
      break;
    case 'append_node_after':
      appendNodeAfter(g, patch);
      break;
    default:
      throw new Error(`不支持的 AI 节点补丁操作：${patch.op}`);
  }
}

function updateCellForm(g: mxGraph, patch: CanvasPatchOperation) {
  const cell = requirePatchCell(g, patch.nodeId);
  const form = readCellForm(cell);
  setSimpleJsonPath(form, patch.path, patch.value);
  writeCellForm(g, cell, form);
}

function appendCellFormArrayItem(g: mxGraph, patch: CanvasPatchOperation) {
  const cell = requirePatchCell(g, patch.nodeId);
  const form = readCellForm(cell);
  const key = rootArrayKey(patch.path);
  if (!key) throw new Error('AI 数组补丁缺少路径');
  const current = Array.isArray(form[key]) ? form[key] : [];
  form[key] = [...current, patch.value];
  writeCellForm(g, cell, form);
}

function replaceCellFormArray(g: mxGraph, patch: CanvasPatchOperation) {
  const cell = requirePatchCell(g, patch.nodeId);
  const form = readCellForm(cell);
  const key = rootArrayKey(patch.path);
  if (!key) throw new Error('AI 数组补丁缺少路径');
  form[key] = Array.isArray(patch.value) ? patch.value : [];
  writeCellForm(g, cell, form);
}

function appendNodeAfter(g: mxGraph, patch: CanvasPatchOperation) {
  const source = requirePatchCell(g, patch.afterNodeId);
  const geometry = source.geometry;
  const form = { ...(patch.form ?? {}) };
  const title = String(patch.title || form.name || patch.componentType);
  form.name = form.name || title;

  const doc = window.mxUtils.createXmlDocument();
  const data = doc.createElement('data');
  data.setAttribute('title', title);
  data.setAttribute('form', JSON.stringify(form));
  const occupied = collectVertexBounds(g);
  const position = resolveCellPosition(
    {
      height: geometry?.height ?? 45,
      width: geometry?.width ?? 45,
      x: (geometry?.x ?? 0) + 180,
      y: geometry?.y ?? 0,
    },
    occupied,
    occupied.length,
  );

  const vertex = g.insertVertex(
    g.getDefaultParent(),
    patch.nodeId || null,
    data,
    position.x,
    position.y,
    geometry?.width ?? 45,
    geometry?.height ?? 45,
    patch.componentType,
  );
  g.insertEdge(g.getDefaultParent(), null, null, source, vertex, undefined);
  g.setSelectionCell(vertex);
}

function requirePatchCell(g: mxGraph, id: string | undefined) {
  if (!id) throw new Error('AI 节点补丁缺少节点 ID');
  const cell = g.getModel().getCell(id);
  if (!cell) throw new Error(`AI 节点补丁找不到节点：${id}`);
  return cell;
}

function readCellForm(cell: mxCell): Record<string, any> {
  const value = cell.value ?? cell;
  const raw = value.getAttribute?.('form');
  if (!raw) return {};
  try {
    return JSON.parse(raw);
  } catch {
    return {};
  }
}

function writeCellForm(g: mxGraph, cell: mxCell, form: Record<string, any>) {
  const value = cell.value ?? cell;
  if (!value?.setAttribute) return;
  if (form.name) {
    value.setAttribute('title', String(form.name));
  }
  value.setAttribute('form', JSON.stringify(form));
  g.getModel().setValue(cell, value);
}

function setSimpleJsonPath(
  target: Record<string, any>,
  path: string | undefined,
  value: unknown,
) {
  if (!path?.startsWith('$.') || path.includes('[*]')) {
    throw new Error(`AI 节点补丁路径暂不支持：${path ?? ''}`);
  }
  const keys = path.slice(2).split('.');
  let cursor = target;
  for (let i = 0; i < keys.length - 1; i++) {
    const key = keys[i]!;
    if (!cursor[key] || typeof cursor[key] !== 'object') {
      cursor[key] = {};
    }
    cursor = cursor[key];
  }
  cursor[keys.at(-1)!] = value;
}

function rootArrayKey(path: string | undefined) {
  if (!path?.startsWith('$.')) return '';
  return path.slice(2).replace(/\[\*\].*$/, '').replace(/\[\*\]$/, '');
}

// ─── 图遍历工具 ───────────────────────────────────────────────────────────────

function getPreviousSteps(cell: mxCell): StepNode[] {
  const model = graph.value?.getModel();
  return model
    ? collectPreviousStepsForStep<mxCell>(
        cell.style ?? '',
        cell,
        Object.values(model.cells).filter((candidate) =>
          model.isVertex(candidate),
        ),
        (current) => model.getIncomingEdges(current),
        (current) => model.getOutgoingEdges(current),
      )
    : [];
}

function getNextSteps(cell: mxCell): StepNode[] {
  const model = graph.value?.getModel();
  return model
    ? collectNextSteps<mxCell>(cell, (current) =>
        model.getOutgoingEdges(current),
      )
    : [];
}

// ─── 组件编辑对话框 ───────────────────────────────────────────────────────────────

/** 将焦点拉回画布容器，确保键盘快捷键可用 */
function focusGraph() {
  graphContainer.value?.focus();
}

function openEditDialog(cell: mxCell, isNew = false) {
  const g = graph.value;
  if (!g || !componentDialog.value) return;

  g.setSelectionCell(cell);
  nextTick(() => {
    componentDialog.value?.open(
      cell,
      getPreviousSteps(cell),
      getNextSteps(cell),
      isNew,
    );
  });
}

function handleAiOpenNodeForm(event: Event) {
  const nodeId = String((event as CustomEvent).detail?.nodeId ?? '').trim();
  const g = graph.value;
  if (!nodeId || !g) return;
  const cell = g.getModel().getCell(nodeId);
  if (cell?.isVertex?.()) {
    openEditDialog(cell);
    return;
  }
  ElMessage.warning('未找到对应节点表单');
}

window.addEventListener('ai-chat:open-node-form', handleAiOpenNodeForm);

// ─── 拖拽放置（通过 mxUtils.makeDraggable 触发的自定义事件） ──────────────────────

function handleStepDropped(event: Event) {
  const detail = (event as CustomEvent).detail;
  const cell = detail?.cell as mxCell | undefined;
  const isNew = detail?.isNew ?? false;
  if (cell) {
    openEditDialog(cell, isNew);
  }
}

// ─── 画布事件 ─────────────────────────────────────────────────────────────────

/** 已注册的事件回调，用于 onBeforeUnmount 统一清理 */
const listeners: Array<{
  fn: (...args: any[]) => void;
  name: string;
  target: any;
}> = [];

/**
 * 记录最后一次 insertEdge 的时间戳，用于防止连线结束时
 * 紧随的 CLICK 事件误打开编辑对话框或触发边模式切换。
 */
let lastEdgeInsertTime = 0;

function bindGraphEvent(
  target: any,
  name: string,
  fn: (...args: any[]) => void,
) {
  target.addListener(name, fn);
  listeners.push({ target, name, fn });
}

function setupGraphEvents() {
  const g = graph.value;
  if (!g) return;

  // ── 拖拽放置事件（从 ComponentPanel 通过 mxUtils.makeDraggable 触发） ──
  g.container.addEventListener('etl:step-dropped', handleStepDropped);

  // ── CLICK: 点击节点 → 打开编辑；点击边 → distribute/copy 模式切换 ──
  // 对应旧框架 CanvasCom.vue 1011-1063 行
  bindGraphEvent(g, window.mxEvent.CLICK, (_: any, evt: any) => {
    const cell = evt.getProperty('cell') as mxCell | undefined;
    const mouse = evt.getProperty('event') as MouseEvent | undefined;
    if (!cell || !mouse || mouse.button !== 0) return;

    // 防止连线刚结束时触发的 CLICK 事件被误处理
    if (Date.now() - lastEdgeInsertTime < 300) return;

    if (cell.isVertex()) {
      openEditDialog(cell);
    } else if (cell.isEdge() && props.shell.category === '2') {
      // 仅 Trans 类型时，线段可以点击切换 distribute/copy 模式
      handleEdgeClick(g, cell);
    }
  });

  // ── CELL_CONNECTED: 连线完成后的完整处理 ──
  // 对应旧框架 CanvasCom.vue 1116-1247 行
  bindGraphEvent(g, window.mxEvent.CELL_CONNECTED, (_: any, evt: any) => {
    const edge = evt.getProperty('edge') as mxCell | undefined;
    if (!edge?.source || !edge?.target) return;

    // 记录连线时间，防止后续 CLICK 事件误触发
    lastEdgeInsertTime = Date.now();

    const source = edge.source;
    const target = edge.target;

    if (props.shell.category === '1') {
      // ── Job 类型：输出条件选择（无条件/true/false） ──
      handleJobConnection(g, source, target, edge);
    } else if (props.shell.category === '2') {
      // ── Trans 类型：循环检测 + 错误端口/Case 对话框 ──
      handleTransConnection(g, source, target, edge);
    }
  });

  // ── REMOVE_CELLS: 删除节点/边 → 清理命名计数器 + distribute 状态 ──
  // 对应旧框架 CanvasCom.vue 1067-1112 行
  bindGraphEvent(g, window.mxEvent.REMOVE_CELLS, (_: any, evt: any) => {
    const cells = (evt.getProperty('cells') as mxCell[]) || [];

    // 1. 清理顶点命名计数器
    for (const cell of cells) {
      if (!cell.vertex) continue;
      const title = cell.getAttribute('title') ?? '';
      const nr = title.match(/\d+$/g);
      const baseName = title.replaceAll(/\d+$/g, '');
      if (baseName) removeNodeName(baseName, nr ? Number(nr[0]) : 0);
    }

    // 2. 清理被删边关联的源节点 distribute/error 状态（仅 Trans）
    if (props.shell.category === '2') {
      handleRemoveCellsDistribute(g, cells);
    }
  });
}

// ─── Trans 边点击：distribute / copy 模式切换 ─────────────────────────────────────

/**
 * 点击 Trans 类型的边，切换源节点的 distribute/copy 模式
 * 对应旧框架 CanvasCom.vue 1025-1060 行
 */
function handleEdgeClick(g: mxGraph, edge: mxCell) {
  const source = edge.source;
  if (!source) return;

  let form: Record<string, any> = {};
  try {
    form = JSON.parse(source.getAttribute('form') || '{}');
  } catch {
    /* ignore */
  }

  let error: Record<string, boolean> = {};
  try {
    error = JSON.parse(source.getAttribute('error') || '{}');
  } catch {
    /* ignore */
  }

  const targetId = edge.target?.id;
  // 如果当前边指向的是错误端口目标，忽略
  if (targetId && error[targetId]) return;

  if (form.distribute === false) {
    // 当前是 copy 模式 → 切换为 distribute 模式
    // 清除所有非错误端口的边标签
    for (const e of source.edges || []) {
      const eTargetId = e.target?.id ?? '';
      if (source.id !== eTargetId && !error[eTargetId]) {
        g.getModel().setValue(e, null);
      }
    }
    form.distribute = true;
    source.setAttribute('form', JSON.stringify(form));
  } else {
    // 当前是 distribute 模式 → 切换为 copy 模式（需要至少 2 条非错误端口出边）
    let errorTargetSize = 0;
    for (const e of source.edges || []) {
      const eTargetId = e.target?.id ?? '';
      if (source.id !== eTargetId && error[eTargetId]) {
        errorTargetSize++;
      }
    }
    const normalEdges = (source.edges || []).length - errorTargetSize;
    if (normalEdges > 1) {
      // 给所有非错误端口边添加 copy 图标
      for (const e of source.edges || []) {
        const eTargetId = e.target?.id ?? '';
        if (source.id !== eTargetId && !error[eTargetId]) {
          g.getModel().setValue(e, '\u{1F4CB}'); // 📋 copy icon
        }
      }
      form.distribute = false;
      source.setAttribute('form', JSON.stringify(form));
    }
  }
}

// ─── Job 连接处理：输出条件选择 ────────────────────────────────────────────────────

/**
 * Job 类型连线完成后的输出条件处理
 * 对应旧框架 CanvasCom.vue 1121-1180 行
 */
function handleJobConnection(
  g: mxGraph,
  source: mxCell,
  target: mxCell,
  edge: mxCell,
) {
  const tid = target.id ?? '';
  // 默认边样式颜色
  const defaultStyle = `${window.mxConstants.STYLE_STROKECOLOR}=#00897C;${window.mxConstants.STYLE_FONTCOLOR}=#00897C;`;
  let link: Record<string, number> = {};
  try {
    link = JSON.parse(source.getAttribute('link') || '{}');
  } catch {
    /* ignore */
  }

  if (source.style === 'JobEntrySpecial') {
    // JobEntrySpecial → 默认无条件输出
    link[tid] = 0;
    source.setAttribute('link', JSON.stringify(link));
    g.getModel().setValue(
      edge,
      createJobHopLabel(0, readJobParallel(source)),
    );
    g.getModel().setStyle(edge, defaultStyle);
  } else {
    // 其他 Job 节点 → 弹出选择对话框
    ElMessageBox({
      title: '输出条件',
      message: '请选择此连接的输出条件',
      showCancelButton: true,
      distinguishCancelAndClose: true,
      confirmButtonText: '无条件',
      cancelButtonText: 'True / False',
      type: 'info',
    })
      .then(() => {
        // 无条件
        link[tid] = 0;
        source.setAttribute('link', JSON.stringify(link));
        g.getModel().setValue(
          edge,
          createJobHopLabel(0, readJobParallel(source)),
        );
        g.getModel().setStyle(edge, defaultStyle);
      })
      .catch((action: string) => {
        // distinguishCancelAndClose: true 时，action 可能为 'cancel' 或 'close'
        // 仅 'cancel'（用户点击按钮）才继续下一步，'close'（ESC/X）静默忽略
        if (action !== 'cancel') return;
        // 用户选择 True/False，再弹一次
        ElMessageBox({
          title: '输出条件',
          message: '选择 True 或 False',
          showCancelButton: true,
          confirmButtonText: 'True',
          cancelButtonText: 'False',
          type: 'warning',
        })
          .then(() => {
            // True
            const trueStyle = `${window.mxConstants.STYLE_STROKECOLOR}=#00a300;${window.mxConstants.STYLE_FONTCOLOR}=#00a300;`;
            link[tid] = 1;
            source.setAttribute('link', JSON.stringify(link));
            g.getModel().setValue(
              edge,
              createJobHopLabel(1, readJobParallel(source)),
            );
            g.getModel().setStyle(edge, trueStyle);
          })
          .catch((action: string) => {
            // 仅 'cancel' 才是用户主动选择 False；'close' (ESC/X) 静默忽略
            if (action === 'cancel') {
              const falseStyle = `${window.mxConstants.STYLE_STROKECOLOR}=#ff0000;${window.mxConstants.STYLE_FONTCOLOR}=#ff0000;`;
              link[tid] = 2;
              source.setAttribute('link', JSON.stringify(link));
              g.getModel().setValue(
                edge,
                createJobHopLabel(2, readJobParallel(source)),
              );
              g.getModel().setStyle(edge, falseStyle);
            }
          });
      });
  }
}

function refreshJobOutgoingHopLabels(g: mxGraph, source: mxCell) {
  for (const edge of g.getModel().getOutgoingEdges(source)) {
    if (!edge.target) continue;
    g.getModel().setValue(
      edge,
      createJobHopLabel(
        readJobHopCondition(source, edge.target),
        readJobParallel(source),
      ),
    );
  }
}

function refreshAllJobHopLabels(g: mxGraph) {
  for (const cell of Object.values(g.getModel().cells)) {
    if (cell.vertex) {
      refreshJobOutgoingHopLabels(g, cell);
    }
  }
}

function handleStepSaved(cell: mxCell) {
  const g = graph.value;
  if (!g || props.shell.category !== '1') return;
  refreshJobOutgoingHopLabels(g, cell);
}

// ─── Trans 连接处理：循环检测 + 错误端口/Case 对话框 ─────────────────────────────────

/**
 * Trans 类型连线完成后的处理
 * 对应旧框架 CanvasCom.vue 1181-1243 行
 */
function handleTransConnection(
  g: mxGraph,
  source: mxCell,
  target: mxCell,
  edge: mxCell,
) {
  // 1. 循环检测
  if (hasCycle(source, target)) {
    ElMessage.error('不允许形成循环引用');
    g.removeCells([edge], true);
    return;
  }

  // 2. 错误端口组件对话框
  if (HAS_ERROR_PORT_COMP_ARRAY.includes(source.style ?? '')) {
    const tid = target.id ?? '';
    let error: Record<string, boolean> = {};
    try {
      error = JSON.parse(source.getAttribute('error') || '{}');
    } catch {
      /* ignore */
    }

    ElMessageBox.confirm('请选择输出模式：正常输出或异常输出', '输出模式', {
      confirmButtonText: '正常输出',
      cancelButtonText: '异常输出',
      type: 'info',
      distinguishCancelAndClose: true,
    })
      .then(() => {
        // 正常输出 → 清除该目标的错误标记
        if (error[tid]) {
          delete error[tid];
          source.setAttribute('error', JSON.stringify(error));
        }
      })
      .catch((action: string) => {
        // 仅 'cancel' 才是用户主动选择异常输出；'close' (ESC/X) 静默忽略
        if (action !== 'cancel') return;
        error[tid] = true;
        source.setAttribute('error', JSON.stringify(error));
        const errorStyle = `${window.mxConstants.STYLE_STROKECOLOR}=#ff0000;${window.mxConstants.STYLE_FONTCOLOR}=#ff0000;`;
        g.getModel().setValue(edge, '\u26A0'); // ⚠
        g.getModel().setStyle(edge, errorStyle);
      });
    return;
  }

  // 3. Case 组件对话框（当前 HAS_CASE_COMP_ARRAY 为空，保留扩展点）
  if (HAS_CASE_COMP_ARRAY.includes(source.style ?? '')) {
    ElMessageBox.confirm('请选择输出模式：默认输出或条件输出', '输出模式', {
      confirmButtonText: '默认输出',
      cancelButtonText: '条件输出',
      type: 'info',
      distinguishCancelAndClose: true,
    })
      .then(() => {
        g.getModel().setValue(edge, '\u2139'); // ℹ info
      })
      .catch((action: string) => {
        // 仅 'cancel' 才是用户主动选择；'close' (ESC/X) 静默忽略
        if (action === 'cancel') {
          g.getModel().setValue(edge, '\u2753'); // ❓ help
        }
      });
  }
}

// ─── REMOVE_CELLS distribute 状态清理 ──────────────────────────────────────────────

/**
 * 删除边时，清理关联源节点的 distribute 状态和 error 引用
 * 对应旧框架 CanvasCom.vue 1067-1112 行
 */
function handleRemoveCellsDistribute(g: mxGraph, cells: mxCell[]) {
  // 收集被删边的源节点（排除同时被选中的源节点）
  const selectedIds = new Set(
    (g.getSelectionModel().cells || []).map((c: mxCell) => c.id),
  );
  const sources: mxCell[] = [];
  for (const cell of cells) {
    if (!cell.isEdge() || !cell.source) continue;
    const src = cell.source;
    if (selectedIds.has(src.id)) continue;
    if (!sources.some((s) => s.id === src.id)) {
      sources.push(src);
    }
  }
  if (sources.length === 0) return;

  // 被删边的 id 集合，用于从 source.edges 中排除已删除的边
  const removedEdgeIds = new Set(
    cells.filter((c) => c.isEdge()).map((c) => c.id),
  );

  for (const source of sources) {
    // 过滤掉正在被删除的边，只保留真正剩余的边
    const remainingEdges = (source.edges || []).filter(
      (e: mxCell) => !removedEdgeIds.has(e.id),
    );

    let error: Record<string, boolean> = {};
    try {
      error = JSON.parse(source.getAttribute('error') || '{}');
    } catch {
      /* ignore */
    }
    // 仅计算目标仍在剩余边中的 error 条目，避免多减导致 edgeCount 为负
    let errorCount = 0;
    for (const e of remainingEdges) {
      const tid = e.target?.id;
      if (tid && error[tid]) errorCount++;
    }

    // 计算剩余出边数（排除错误端口边和自环边）
    let selfLoopCount = 0;
    for (const e of remainingEdges) {
      if (e.target?.id === source.id) selfLoopCount++;
    }
    const edgeCount = remainingEdges.length - errorCount - selfLoopCount;

    // 剩余边不足 2 条时，重置为 distribute 模式
    if (edgeCount < 2) {
      let form: Record<string, any> = {};
      try {
        form = JSON.parse(source.getAttribute('form') || '{}');
      } catch {
        /* ignore */
      }
      form.distribute = true;
      source.setAttribute('form', JSON.stringify(form));
      // 清除所有非自环边的标签
      for (const e of remainingEdges) {
        if (e.target?.id !== source.id) {
          g.getModel().setValue(e, null);
        }
      }
    }

    // 清除已不存在的错误引用（旧框架此处有 bug，会清除所有剩余边的 error 标记，
    // 新框架修正为仅清除目标已不在剩余边中的 error 条目）
    const remainingTargetIds = new Set<string>();
    for (const e of remainingEdges) {
      if (e.target?.id) remainingTargetIds.add(e.target.id);
    }
    for (const targetId of Object.keys(error)) {
      if (!remainingTargetIds.has(targetId)) {
        delete error[targetId];
      }
    }
    source.setAttribute('error', JSON.stringify(error));
  }
}

/** 环路检测（DFS） */
function hasCycle(source: mxCell, target: mxCell): boolean {
  const g = graph.value;
  if (!g || source === target) return true;

  const model = g.getModel();
  const visited = new Set<string>();
  const stack: mxCell[] = [target];

  while (stack.length > 0) {
    const current = stack.pop()!;
    if (current === source) return true;
    if (current.id && !visited.has(current.id)) {
      visited.add(current.id);
      for (const edge of model.getOutgoingEdges(current)) {
        if (edge.target?.id && !visited.has(edge.target.id)) {
          stack.push(edge.target);
        }
      }
    }
  }
  return false;
}

// ─── 键盘快捷键 ───────────────────────────────────────────────────────────────

/**
 * 判断当前焦点是否在可编辑元素中（input / textarea / contenteditable）
 * 用于避免在用户输入文字时误触发画布快捷键
 *
 * 注意：画布容器 div 带有 tabindex="-1"，点击 cell 后焦点可能落在
 * 容器本身或其内部 SVG 元素上，这些情况不应视为"正在编辑"。
 */
function isEditingElement(): boolean {
  const el = document.activeElement;
  if (!el) return false;
  // 焦点在画布容器内部 → 不是编辑状态，允许快捷键
  if (graphContainer.value?.contains(el)) return false;
  const tag = el.tagName.toLowerCase();
  if (tag === 'input' || tag === 'textarea' || tag === 'select') return true;
  if ((el as HTMLElement).isContentEditable) return true;
  return false;
}

// ─── 内部剪贴板（持久化到 sessionStorage，支持跨画布粘贴） ────────────────────

/** 深拷贝 mxCell 的 XML Element value 为普通对象 */
function cellValueToRecord(cell: mxCell): Record<string, string> {
  const attrs: Record<string, string> = {};
  const v = cell.value ?? cell;
  if (v?.attributes) {
    for (let i = 0; i < v.attributes.length; i++) {
      const attr = v.attributes[i];
      attrs[attr.name] = attr.value;
    }
  }
  return attrs;
}

/** 将普通对象还原为 XML Element */
function recordToXmlElement(record: Record<string, string>): Element {
  const doc = window.mxUtils.createXmlDocument();
  const el = doc.createElement('data');
  for (const [k, v] of Object.entries(record)) {
    el.setAttribute(k, v);
  }
  return el;
}

function handleCopy() {
  const g = graph.value;
  if (!g) return;

  const selected = g.getSelectionCells();
  const vertices = selected.filter((c) => c.vertex);
  if (vertices.length === 0) return;

  // 建立 vertex → index 映射，用于边的引用
  const vertexIndexMap = new Map<mxCell, number>();
  vertices.forEach((v, i) => vertexIndexMap.set(v, i));

  const clipVertices = vertices.map((v) => ({
    originalId: String(v.id ?? ''),
    value: cellValueToRecord(v),
    style: v.getStyle() ?? '',
    x: v.geometry?.x ?? 0,
    y: v.geometry?.y ?? 0,
    width: v.geometry?.width ?? 45,
    height: v.geometry?.height ?? 45,
  }));

  // 收集选中顶点之间的连线
  const edges = selected.filter((c) => c.edge);
  const clipEdges: Array<{
    sourceIndex: number;
    style: string;
    targetIndex: number;
  }> = [];
  for (const edge of edges) {
    const si = edge.source ? vertexIndexMap.get(edge.source) : undefined;
    const ti = edge.target ? vertexIndexMap.get(edge.target) : undefined;
    if (si !== undefined && ti !== undefined) {
      clipEdges.push({
        style: edge.getStyle() ?? '',
        sourceIndex: si,
        targetIndex: ti,
      });
    }
  }

  setClipboard({ vertices: clipVertices, edges: clipEdges });
}

function handlePaste() {
  const g = graph.value;
  const data = getClipboard();
  if (!g || data.vertices.length === 0) return;

  const offsetX = 50;
  const offsetY = 50;
  const newCells: mxCell[] = [];
  const indexToCell = new Map<number, mxCell>();
  const idMapping = new Map<string, string>();
  const pastedVertices: Array<{
    attrs: Record<string, string>;
    vertex: mxCell;
  }> = [];

  const model = g.getModel();
  model.beginUpdate();
  try {
    // 1. 粘贴顶点
    for (let i = 0; i < data.vertices.length; i++) {
      const entry = data.vertices[i]!;
      const attrs = { ...entry.value };
      // 提取基础名称（去掉尾部数字），通过 generateNodeName 生成不重复的名称
      const baseName = (attrs.title ?? '').replaceAll(/\d+$/g, '');
      const newName = baseName
        ? generateNodeName(baseName)
        : (attrs.title ?? '');
      if (attrs.title) attrs.title = newName;
      if (attrs.form) {
        try {
          const form = JSON.parse(attrs.form);
          if (form.name) form.name = newName;
          attrs.form = JSON.stringify(form);
        } catch {
          /* keep original */
        }
      }

      const cellData = recordToXmlElement(attrs);
      const vertex = g.insertVertex(
        g.getDefaultParent(),
        null,
        cellData,
        entry.x + offsetX,
        entry.y + offsetY,
        entry.width,
        entry.height,
        entry.style,
      );
      newCells.push(vertex);
      indexToCell.set(i, vertex);
      pastedVertices.push({ attrs, vertex });
      if (entry.originalId && vertex.id !== null) {
        idMapping.set(entry.originalId, String(vertex.id));
      }
    }

    // 节点均已获得新 ID 后，重写表单中保存的节点引用。
    for (const { attrs, vertex } of pastedVertices) {
      if (!attrs.form || idMapping.size === 0) continue;
      try {
        const form = JSON.parse(attrs.form);
        const remapped = remapClipboardReferences(form, idMapping);
        vertex.setAttribute('form', JSON.stringify(remapped));
      } catch {
        /* keep original */
      }
    }

    // 2. 粘贴连线
    for (const edgeData of data.edges) {
      const source = indexToCell.get(edgeData.sourceIndex);
      const target = indexToCell.get(edgeData.targetIndex);
      if (source && target) {
        const edge = g.insertEdge(
          g.getDefaultParent(),
          null,
          null,
          source,
          target,
          edgeData.style,
        );
        newCells.push(edge);
      }
    }
  } finally {
    model.endUpdate();
  }

  if (newCells.length > 0) {
    g.setSelectionCells(newCells);
    // 更新剪贴板偏移，使连续粘贴依次错开
    setClipboard({
      vertices: data.vertices.map((e) => ({
        ...e,
        x: e.x + offsetX,
        y: e.y + offsetY,
      })),
      edges: data.edges,
    });
  }
}

function handleCut() {
  const g = graph.value;
  if (!g) return;
  handleCopy();
  const cells = g.getSelectionCells().filter((c) => c.vertex || c.edge);
  if (cells.length > 0) {
    g.getModel().beginUpdate();
    try {
      g.removeCells(cells, true);
    } finally {
      g.getModel().endUpdate();
    }
  }
}

/**
 * document 级别的键盘监听（解决 mxKeyHandler 无法接收焦点的问题）
 *
 * 根因：mxKeyHandler 将 keydown 事件绑定在 graph.container（一个 div）上，
 * 但该 div 没有 tabindex，无法获取焦点。用户点击 cell 后焦点停留在内部 SVG 元素，
 * 事件不会冒泡到容器 div，导致 mxKeyHandler 永远收不到键盘事件。
 *
 * 修复：所有快捷键统一在 document 级别监听，覆盖所有焦点场景。
 */
function onDocumentKeyDown(evt: KeyboardEvent) {
  const g = graph.value;
  if (!g || !isReady.value) return;
  if (isEditingElement()) return;

  // 当焦点不在画布容器内时（如日志输出区域），不拦截快捷键，让浏览器默认行为生效
  const container = g.container as HTMLElement;
  if (!container.contains(evt.target as Node)) return;

  const isCtrl = evt.ctrlKey || evt.metaKey;

  if (isCtrl) {
    switch (evt.key.toLowerCase()) {
      case 'a': {
        evt.preventDefault();
        g.selectAll();
        break;
      }
      case 'c': {
        evt.preventDefault();
        handleCopy();
        break;
      }
      case 's': {
        evt.preventDefault();
        handleSave();
        break;
      }
      case 'v': {
        evt.preventDefault();
        handlePaste();
        break;
      }
      case 'x': {
        evt.preventDefault();
        handleCut();
        break;
      }
      case 'y': {
        evt.preventDefault();
        undoManager.value?.redo();
        if (graph.value) rebuildNodeNameCounters(graph.value);
        break;
      }
      case 'z': {
        evt.preventDefault();
        undoManager.value?.undo();
        if (graph.value) rebuildNodeNameCounters(graph.value);
        break;
      }
    }
    return;
  }

  // Delete (46) 或 Backspace (8) → 删除选中节点
  if (evt.key === 'Delete' || evt.key === 'Backspace') {
    const cells = g.getSelectionCells().filter((c) => c.vertex || c.edge);
    if (cells.length === 0) return;
    evt.preventDefault();
    g.getModel().beginUpdate();
    try {
      g.removeCells(cells, true);
    } finally {
      g.getModel().endUpdate();
    }
  }
}

function setupKeyHandler() {
  // 所有快捷键统一走 document 级别监听，不再使用 mxKeyHandler
  document.addEventListener('keydown', onDocumentKeyDown);
}

// ─── 工具栏操作 ───────────────────────────────────────────────────────────────

async function saveCurrentShellContent(showSuccessMessage = true) {
  const xml = exportToCompressedXml();
  if (!xml || !props.shell.id) {
    if (!props.shell.id) ElMessage.warning('Shell ID 不存在，无法保存');
    return false;
  }
  const shellId = props.shell.id;

  saving.value = true;
  try {
    const saved = await saveShellContentApi({ id: shellId, content: xml });
    if (saved.version != null) shellVersion.value = saved.version;
    syncCanvasSavedVersion(shellId, saved.version);
    if (showSuccessMessage) {
      ElMessage.success('保存成功');
    }
    return true;
  } catch {
    ElMessage.error('保存失败，请重试');
    return false;
  } finally {
    saving.value = false;
  }
}

async function handleSave() {
  await saveCurrentShellContent();
}

// ─── 运行 / 停止 ─────────────────────────────────────────────────────────────

function generateUuid(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replaceAll(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
  });
}

/** 追加一行带时间戳的日志 */
function appendLog(msg: string) {
  logContent.value += `[${formatDateTime(Date.now())}] ${msg}\n`;
}

// 日志内容变化时自动滚动到底部
watch(logContent, () => {
  nextTick(() => {
    const wrap = logScrollbar.value?.wrapRef;
    if (wrap) wrap.scrollTop = wrap.scrollHeight;
  });
});

async function handleRun() {
  if (!props.shell.id) {
    ElMessage.warning('Shell ID 不存在，无法执行');
    return;
  }

  const xml = exportToCompressedXml();
  if (!xml) return;

  executing.value = true;
  startExecuteWatchdog();
  logContent.value = '';
  stepsData.value = [];
  disposeCharts();
  snapShotData.value = [];
  activeTab.value = 'log';
  panelVisible.value = true; // 执行时自动展开面板
  appendLog('开始执行...');

  currentUuid = generateUuid();
  abortController.value = new AbortController();

  // 订阅 WebSocket 主题，接收后端实时推送的执行日志
  wsUnsubscribe = subscribe(`/topic/${currentUuid}`, async (body: any) => {
    // 解压并追加日志
    if (body.log) {
      try {
        const logText = await gunzipBase64(body.log);
        if (logText) {
          logContent.value += logText;
          // 确保以换行结尾
          if (!logContent.value.endsWith('\n')) {
            logContent.value += '\n';
          }
        }
      } catch (error) {
        console.warn('[STOMP] log decompress failed:', error);
      }
    }

    // 后端推送的错误信息
    if (body.error) {
      appendLog(`错误: ${body.error}`);
    }

    // 执行结束：running = false
    if (body.running === false) {
      appendLog('执行完成');
      executing.value = false;
      stopExecuteWatchdog();
      // 保存聚合统计和性能指标数据
      if (body.steps) stepsData.value = body.steps;
      if (body.snapShot) {
        disposeCharts();
        snapShotData.value = body.snapShot;
        if (activeTab.value === 'charts') {
          nextTick(() => renderCharts());
        }
      }
      wsUnsubscribe?.();
      wsUnsubscribe = null;
    }
  });

  try {
    await executeShellApi(
      currentUuid,
      {
        id: props.shell.id,
        name: props.shell.name || '',
        category: props.shell.category,
        content: xml,
      },
      { signal: abortController.value.signal },
    );
    // API 调用完成但 WebSocket 可能仍在推送日志，不急于标记完成
    // 最终状态由 WebSocket 的 running=false 消息决定
  } catch (error: any) {
    const isCancelled =
      error?.name === 'AbortError' || error?.name === 'CanceledError';
    appendLog(
      isCancelled ? '已取消执行' : `执行失败: ${error?.message || '未知错误'}`,
    );
    if (!isCancelled) console.warn('[ETL Execute]', error);
    executing.value = false;
    stopExecuteWatchdog();
    wsUnsubscribe?.();
    wsUnsubscribe = null;
  } finally {
    abortController.value = null;
  }
}

async function handleStop() {
  if (!props.shell.id) return;

  try {
    await stopShellApi({ id: props.shell.id, payload: currentUuid });
    appendLog('正在停止...');
  } catch {
    // 静默
  }
  abortController.value?.abort();
  executing.value = false;
  stopExecuteWatchdog();
  // 取消 WebSocket 日志订阅
  wsUnsubscribe?.();
  wsUnsubscribe = null;
}

// ─── 性能指标图表 ──────────────────────────────────────────────────────────────

const chartDimensionLabels: Record<string, string> = {
  linesInput: '输入行数',
  linesOutput: '输出行数',
  linesRead: '读取行数',
  linesRejected: '拒绝行数',
  linesUpdated: '更新行数',
  linesWritten: '写入行数',
  inputBufferSize: '输入缓冲区',
  outputBufferSize: '输出缓冲区',
};

function disposeCharts() {
  for (const instance of chartInstances) {
    instance.dispose();
  }
  chartInstances.length = 0;
}

function renderCharts() {
  disposeCharts();
  for (const snap of snapShotData.value) {
    const dom = document.getElementById(`snapShot_${snap.id}`);
    if (!dom) continue;

    const perfList: any[] = snap.performanceVos ?? [];
    if (perfList.length === 0) continue;

    // 第一阶段：转换每条数据，过滤无效字段，翻译维度名为中文
    const dimensions: string[] = [];
    const rawRows: Record<string, any>[] = [];

    for (const item of perfList) {
      const row: Record<string, any> = {};
      for (const [key, value] of Object.entries(item)) {
        // 跳过 seqNr 和 <=0 的数值
        if (key === 'seqNr') continue;
        if (typeof value === 'number' && value <= 0) continue;

        if (key === 'date') {
          const d = new Date(value as any);
          const label = `${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}:${d.getSeconds().toString().padStart(2, '0')}.${d.getMilliseconds().toString().padStart(3, '0')}`;
          row.date = label;
          if (!dimensions.includes('date')) dimensions.push('date');
        } else if (key in chartDimensionLabels) {
          const dimName = chartDimensionLabels[key]!;
          row[dimName] = typeof value === 'number' ? value : 0;
          if (!dimensions.includes(dimName)) dimensions.push(dimName);
        }
      }
      rawRows.push(row);
    }

    if (dimensions.length < 2) continue; // 至少需要 date + 一个指标

    // 第二阶段：确保所有数值字段为 number
    for (let i = 1; i < dimensions.length; i++) {
      for (const row of rawRows) {
        const val = row[dimensions[i]!];
        row[dimensions[i]!] = typeof val === 'number' && !isNaN(val) ? val : 0;
      }
    }

    // 第三阶段：合并同一时间点的数据（求和）
    const mergedSource = rawRows.reduce<Record<string, any>[]>((acc, row) => {
      const existing = acc.find((r) => r.date === row.date);
      if (existing) {
        for (const dim of dimensions) {
          if (dim !== 'date' && typeof row[dim] === 'number') {
            existing[dim] = (existing[dim] ?? 0) + row[dim];
          }
        }
      } else {
        acc.push({ ...row });
      }
      return acc;
    }, []);

    // 构建 series：每个非 date 维度一条线
    const series = dimensions.slice(1).map(() => ({ type: 'line' as const }));

    const chart = echarts.init(dom);
    chartInstances.push(chart);
    chart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { bottom: 0, textStyle: { fontSize: 10 } },
      grid: { top: 10, right: 16, bottom: 40, left: 50 },
      dataset: {
        dimensions,
        source: mergedSource,
      },
      xAxis: { type: 'category' },
      yAxis: { type: 'value', axisLabel: { fontSize: 10 } },
      dataZoom: [
        { type: 'inside', start: 0, end: 40, zoomLock: true },
        { start: 0, end: 40, zoomLock: true },
      ],
      series,
    });
  }
}

function onTabChange(tab: number | string) {
  if (String(tab) === 'charts' && snapShotData.value.length > 0) {
    nextTick(() => renderCharts());
  }
}

// ─── 发布 / 历史 / 回滚 ─────────────────────────────────────────────────────────

/** 发布当前脚本 */
async function handlePublish() {
  if (!props.shell.id) {
    ElMessage.warning('Shell ID 不存在');
    return;
  }
  if (publishing.value) {
    return;
  }
  publishing.value = true;
  try {
    const saved = await saveCurrentShellContent(false);
    if (!saved) {
      return;
    }
    const { value: description } = await ElMessageBox.prompt(
      '请输入版本描述（至少 6 个字符）',
      '确认发布',
      {
        confirmButtonText: '发布',
        cancelButtonText: '取消',
        inputPattern: /.{6,}/,
        inputErrorMessage: '描述不能少于 6 个字符',
        inputType: 'textarea',
      },
    );
    await publishShellApi({ id: props.shell.id, payload: description });
    ElMessage.success('发布版本已生成');
  } catch {
    // 用户取消，静默
  } finally {
    publishing.value = false;
  }
}

/** 打开发布历史对话框 */
async function handleHistory() {
  if (!props.shell.id) return;
  historyDialogVisible.value = true;
  historyPage.value = 1;
  await loadHistory();
}

async function loadHistory() {
  if (!props.shell.id) return;
  historyLoading.value = true;
  try {
    const res = await fetchShellPublishesApi({
      id: props.shell.id,
      pageNo: historyPage.value,
      pageSize: historyPageSize.value,
    });
    historyList.value = res.items ?? [];
    historyTotal.value = res.total ?? 0;
  } catch {
    historyList.value = [];
  } finally {
    historyLoading.value = false;
  }
}

/** 回滚到某个历史版本 */
async function handleRollback(publishId: number) {
  try {
    await ElMessageBox.confirm(
      '确认回滚到该版本？当前画布内容将被替换。',
      '请确认',
      {
        confirmButtonText: '确认',
        cancelButtonText: '取消',
        type: 'warning',
      },
    );
    const content = await fetchShellPublishContentApi(publishId);
    if (content) {
      const g = graph.value;
      if (!g) return;
      // 清空当前画布并导入回滚内容
      const model = g.getModel();
      model.beginUpdate();
      try {
        const root = model.getRoot();
        const children = root.children?.slice() ?? [];
        for (const child of children) {
          if (child !== root) {
            g.removeCells([child], true);
          }
        }
      } finally {
        model.endUpdate();
      }
      importFromCompressedXml(content);
      if (graph.value) {
        rebuildNodeNameCounters(graph.value);
        if (props.shell.category === '1') {
          refreshAllJobHopLabels(graph.value);
        }
      }
      ElMessage.success('回滚成功，请手动保存');
    }
  } catch {
    // 用户取消，静默
  }
}

function goBack() {
  router.push('/etl-design');
}

// ─── 生命周期 ─────────────────────────────────────────────────────────────────

/** 将内容导入画布（带防重入保护） */
function loadContent(content: string) {
  if (!content || contentLoaded) return;
  contentLoaded = true;
  importFromCompressedXml(content);
  if (graph.value) {
    rebuildNodeNameCounters(graph.value);
    if (props.shell.category === '1') {
      refreshAllJobHopLabels(graph.value);
    }
  }
}

// 画布就绪时：绑定事件 + 加载内容
watch(isReady, (ready) => {
  if (!ready) return;
  setupGraphEvents();
  setupKeyHandler();
  // 始终重建计数器：新画布清空模块级旧数据，有内容则从画布扫描恢复
  rebuildNodeNameCounters(graph.value!);
  if (props.initialContent) loadContent(props.initialContent);
});

// 异步到达的内容（画布已就绪的情况下）
watch(
  () => props.initialContent,
  (content) => {
    if (isReady.value) loadContent(content);
  },
);

onBeforeUnmount(() => {
  // 清理所有画布事件监听
  for (const { target, name, fn } of listeners) {
    target.removeListener?.(fn, name);
  }
  listeners.length = 0;
  // 清理自定义拖拽事件
  graphContainer.value?.removeEventListener(
    'etl:step-dropped',
    handleStepDropped,
  );
  document.removeEventListener('keydown', onDocumentKeyDown);
  document.removeEventListener('mousemove', onDragMove);
  document.removeEventListener('mouseup', onDragEnd);
  window.removeEventListener('ai-chat:open-node-form', handleAiOpenNodeForm);
  disposeCharts();
  wsUnsubscribe?.();
  stopExecuteWatchdog();
  unregisterCanvas(canvasInstanceId);
});
</script>

<template>
  <div class="flex h-full flex-col overflow-hidden">
    <!-- 工具栏 -->
    <div
      class="flex flex-shrink-0 items-center gap-1 border-b border-gray-200 bg-white px-2 py-1.5"
    >
      <div class="items-center text-xs text-gray-500">
        <ElButton size="small" text @click="goBack">
          <IconifyIcon class="mr-1" icon="lucide:arrow-left" />
          返回文件列表
        </ElButton>
        <span class="inline-block max-w-[200px] truncate align-bottom" :title="shell.name">
          {{ shell.name }}
        </span>
        <span
          v-if="executing"
          class="inline-flex items-center gap-1 text-orange-500"
        >
          <span
            class="inline-block h-2 w-2 animate-pulse rounded-full bg-orange-400"
          ></span>
          执行中...
        </span>
      </div>
      <!-- Shell 信息 -->
      <div class="ml-auto flex items-center gap-2 text-xs text-gray-500">
        <ElButtonGroup size="small">
          <ElButton
            :type="executing ? 'danger' : 'success'"
            @click="executing ? handleStop() : handleRun()"
          >
            <IconifyIcon
              :icon="executing ? 'lucide:square' : 'lucide:play'"
              :size="14"
              class="mr-1"
            />
            {{ executing ? '停止' : '运行' }}
          </ElButton>
          <ElButton @click="graph?.zoomIn()">
            <IconifyIcon :size="14" class="mr-1" icon="lucide:zoom-in" />
            放大
          </ElButton>
          <ElButton @click="graph?.zoomOut()">
            <IconifyIcon :size="14" class="mr-1" icon="lucide:zoom-out" />
            缩小
          </ElButton>
        </ElButtonGroup>

        <div class="mx-2 h-4 w-px bg-gray-300"></div>

        <ElButtonGroup size="small">
          <ElButton :loading="saving" type="primary" @click="handleSave">
            <IconifyIcon :size="14" class="mr-1" icon="lucide:save" />
            保存
          </ElButton>
          <ElDropdown
            trigger="click"
            @command="
              (cmd: string) => {
                if (cmd === 'publish') handlePublish();
                else if (cmd === 'history') handleHistory();
              }
            "
          >
            <ElButton
              :disabled="saving || publishing"
              :loading="publishing"
              class="!px-2"
              type="primary"
            >
              <IconifyIcon :size="12" icon="lucide:chevron-down" />
            </ElButton>
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem command="publish">
                  <IconifyIcon :size="14" class="mr-1.5" icon="lucide:upload" />
                  发布
                </ElDropdownItem>
                <ElDropdownItem command="history">
                  <IconifyIcon
                    :size="14"
                    class="mr-1.5"
                    icon="lucide:history"
                  />
                  历史
                </ElDropdownItem>
              </ElDropdownMenu>
            </template>
          </ElDropdown>
        </ElButtonGroup>

        <div class="mx-2 h-4 w-px bg-gray-300"></div>

        <AiCanvasChatButton :shell-id="shell.id" />
      </div>
    </div>

    <!-- 主体区域：左侧面板 + 右侧画布 -->
    <div class="flex flex-1 overflow-hidden">
      <!-- 左侧组件面板：ComponentPanel 内部 ElScrollbar 处理滚动 -->
      <div class="flex w-52 flex-shrink-0 flex-col border-r border-gray-200 bg-white">
        <ComponentPanel :shell-category="shell.category" />
      </div>

      <!-- 右侧画布 + 日志 -->
      <div class="flex flex-1 flex-col overflow-hidden">
        <!-- 画布区域：min-h-0 确保 flex 子项可以收缩，避免撑开 -->
        <div class="relative min-h-0 flex-1 overflow-hidden">
          <div
            ref="graphContainer"
            class="etl-canvas-container h-full w-full bg-white"
            tabindex="-1"
          ></div>
          <!-- 缩略图导航 -->
          <div
            ref="outlineContainer"
            class="absolute right-2 top-2 h-28 w-40 overflow-hidden rounded border border-gray-300 bg-white/80"
          ></div>
        </div>

        <!-- 底部面板收缩条（面板隐藏时） -->
        <div
          v-if="!panelVisible"
          class="flex h-[35px] flex-shrink-0 cursor-pointer justify-center gap-1 border-t border-gray-200 bg-gray-50 py-1 hover:bg-gray-100"
          @click="togglePanel"
        >
          <IconifyIcon
            :size="14"
            class="text-gray-400"
            icon="lucide:chevron-up"
          />
          <span class="text-xs text-gray-500">
            {{ executing ? '执行中...' : '执行日志' }}
          </span>
        </div>

        <!-- 底部日志/统计/指标面板（展开时） -->
        <div
          v-show="panelVisible"
          :style="{ height: `${panelHeight}px` }"
          class="flex flex-shrink-0 flex-col border-t border-gray-200"
        >
          <!-- 拖拽条 -->
          <div
            class="flex h-2 cursor-ns-resize items-center justify-center bg-gray-50 transition-colors hover:bg-blue-100"
            @mousedown="onDragStart"
          >
            <div class="h-0.5 w-10 rounded bg-gray-300"></div>
          </div>
          <!-- 面板头部：收缩按钮 -->
          <div
            class="flex items-center border-b border-gray-100 bg-white px-2 py-0.5"
          >
            <button
              class="text-gray-400 hover:text-gray-600"
              title="收起面板"
              @click="togglePanel"
            >
              <IconifyIcon :size="14" icon="lucide:chevron-down" />
            </button>
          </div>
          <ElTabs
            v-model="activeTab"
            class="etl-bottom-tabs min-h-0 flex-1 overflow-hidden"
            @tab-change="onTabChange"
          >
            <!-- Tab 1: 执行日志 -->
            <ElTabPane label="执行日志" name="log">
              <div class="flex h-full min-h-0 flex-col">
                <div
                  class="flex items-center border-b border-gray-100 px-3 py-0.5"
                >
                  <button
                    class="ml-auto text-xs text-gray-400 hover:text-gray-600"
                    @click="logContent = ''"
                  >
                    清空
                  </button>
                </div>
                <ElScrollbar ref="logScrollbar" class="min-h-0 flex-1 bg-white">
                  <pre
                    class="whitespace-pre-wrap p-2 font-mono text-xs leading-relaxed text-gray-700"
                    >{{ logContent || '暂无日志' }}</pre>
                </ElScrollbar>
              </div>
            </ElTabPane>

            <!-- Tab 2: 聚合统计 -->
            <ElTabPane label="聚合统计" name="step">
              <ElScrollbar class="h-full">
                <ElTable
                  :data="stepsData"
                  :header-cell-style="{
                    background: '#f5f7fa',
                    fontWeight: 600,
                    fontSize: '12px',
                  }"
                  border
                  class="w-full"
                  empty-text="执行完成后显示"
                  size="small"
                  stripe
                >
                  <ElTableColumn label="名称" min-width="120" prop="stepName" />
                  <ElTableColumn
                    align="center"
                    label="副本编码"
                    prop="stepCopy"
                    width="80"
                  />
                  <ElTableColumn
                    align="center"
                    label="执行时间"
                    prop="second"
                    width="90"
                  />
                  <ElTableColumn
                    align="right"
                    label="读取数"
                    prop="totalLinesRead"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="写入数"
                    prop="totalLinesWritten"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="更新数"
                    prop="totalLinesUpdated"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="输入数"
                    prop="totalLinesInput"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="输出数"
                    prop="totalLinesOutput"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="拒绝数"
                    prop="totalLinesRejected"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="错误数"
                    prop="totalErrors"
                    width="70"
                  />
                  <ElTableColumn
                    align="right"
                    label="速度(行/秒)"
                    prop="speed"
                    width="100"
                  />
                </ElTable>
              </ElScrollbar>
            </ElTabPane>

            <!-- Tab 3: 性能指标（仅 Transform） -->
            <ElTabPane
              v-if="shell.category === '2'"
              label="性能指标"
              name="charts"
            >
              <ElScrollbar class="h-full">
                <div
                  v-if="snapShotData.length === 0"
                  class="flex h-full items-center justify-center text-sm text-gray-400"
                >
                  执行完成后显示
                </div>
                <div v-else class="flex flex-wrap">
                  <div
                    v-for="snap in snapShotData"
                    :key="snap.id"
                    class="w-1/2 p-2"
                  >
                    <div
                      class="mb-1 text-center text-xs font-medium text-gray-600"
                    >
                      {{ snap.name }}
                    </div>
                    <div
                      :id="`snapShot_${snap.id}`"
                      class="h-[260px] w-full"
                    ></div>
                  </div>
                </div>
              </ElScrollbar>
            </ElTabPane>
          </ElTabs>
        </div>
      </div>
    </div>

    <!-- 组件编辑对话框 -->
    <ComponentDialog
      ref="componentDialog"
      :shell-context="shellContext"
      @close="focusGraph"
      @saved="handleStepSaved"
    />

    <!-- 发布历史对话框 -->
    <ElDialog
      v-model="historyDialogVisible"
      :close-on-click-modal="false"
      destroy-on-close
      title="发布历史"
      width="720px"
    >
      <ElTable
        :data="historyList"
        :header-cell-style="{ background: '#f5f7fa', fontWeight: 600 }"
        border
        empty-text="暂无发布记录"
        size="small"
        stripe
        v-loading="historyLoading"
      >
        <ElTableColumn label="发布时间" min-width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn
          label="描述"
          min-width="220"
          prop="description"
          show-overflow-tooltip
        />
        <ElTableColumn align="center" label="部署状态" width="100">
          <template #default="{ row }">
            <ElTag :type="row.prod === '1' ? 'success' : 'info'" size="small">
              {{ row.prod === '1' ? '已部署' : '未部署' }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn align="center" label="操作" width="80">
          <template #default="{ row }">
            <ElButton
              link
              size="small"
              type="primary"
              @click="handleRollback(row.id)"
            >
              回滚
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
      <div v-if="historyTotal > historyPageSize" class="mt-3 flex justify-end">
        <ElPagination
          v-model:current-page="historyPage"
          :page-size="historyPageSize"
          :total="historyTotal"
          layout="prev, pager, next"
          size="small"
          @current-change="loadHistory"
        />
      </div>
    </ElDialog>
  </div>
</template>

<style scoped>
/* 强制 SVG 不设置最小尺寸，防止画布撑大布局隐藏底部日志 */
.etl-canvas-container :deep(svg) {
  min-width: 0 !important;
  min-height: 0 !important;
}

/* 确保画布容器填满父级，不随内容伸展 */
.etl-canvas-container {
  overflow: hidden !important;
}

/* 底部 Tab 区域内部撑满 */
.etl-bottom-tabs :deep(.el-tabs__content) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.etl-bottom-tabs :deep(.el-tab-pane) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

/* 左侧组件面板 content 撑满滚动容器高度 */
:deep(.el-scrollbar__view) {
  min-height: 100%;
}
</style>
