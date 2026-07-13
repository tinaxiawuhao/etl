/**
 * ETL Designer — 拖拽 composable (mxGraph 版)
 *
 * 处理从组件面板拖拽到画布的交互。
 * 使用 mxGraph 原生 mxUtils.makeDraggable() 实现，
 * 与旧框架 CanvasCom.vue 的 dragable() 方法逻辑一致。
 */
import type { ShallowRef } from 'vue';

import { STEP_ICON_SIZE } from './useGraphCanvas';

type MxEventWithRelease = {
  release: (element: any) => void;
} & typeof window.mxEvent;

type DragSourceInstance = {
  element?: HTMLElement;
  removeListeners?: () => void;
};

type DragSource = {
  destroy: () => void;
  element: HTMLElement;
};

// ─── composable ──────────────────────────────────────────────────────────────

/**
 * 为组件面板中的步骤项绑定拖拽行为
 */
export function useDragDrop(graphRef: ShallowRef<mxGraph | null>) {
  const dragSources: DragSource[] = [];

  /**
   * 绑定拖拽源到 DOM 元素
   * 对应旧框架 CanvasCom.vue 中 dragable() 的 mxUtils.makeDraggable 逻辑
   */
  function bindDragSource(
    element: HTMLElement,
    stepType: string,
    stepName: string,
  ) {
    releaseDragSource(element);
    const graph = graphRef.value;
    if (!graph) return;

    // 克隆原始元素作为拖拽预览，保留完整组件图标样式
    const dragElt = element.cloneNode(true) as HTMLElement;
    dragElt.style.opacity = '0.8';
    dragElt.style.position = 'absolute';
    dragElt.style.pointerEvents = 'none';
    dragElt.style.width = `${element.offsetWidth}px`;
    dragElt.style.height = `${element.offsetHeight}px`;

    const ds = window.mxUtils.makeDraggable(
      element,
      graph,
      (g: mxGraph, _evt: MouseEvent, _target: any, x: number, y: number) => {
        g.getModel().beginUpdate();
        let vertex: mxCell | null = null;
        try {
          const doc = window.mxUtils.createXmlDocument();
          const data = doc.createElement('data');
          const baseName = stepName.replaceAll(/\d+$/g, '');
          const name = generateNodeName(baseName);
          data.setAttribute('title', name);
          data.setAttribute('form', JSON.stringify({ name }));

          vertex = g.insertVertex(
            g.getDefaultParent(),
            null,
            data,
            x,
            y,
            STEP_ICON_SIZE,
            STEP_ICON_SIZE,
            stepType,
          );
        } finally {
          g.getModel().endUpdate();
        }

        if (vertex) {
          g.setSelectionCell(vertex);
          // 触发自定义事件通知 EtlCanvas 打开编辑对话框
          g.container.dispatchEvent(
            new CustomEvent('etl:step-dropped', {
              detail: { cell: vertex, isNew: true },
            }),
          );
        }
      },
      dragElt,
      null,
      null,
      graph.autoscroll,
      true,
    );

    const dragSource = ds as DragSourceInstance;
    dragSources.push({
      destroy: () => {
        dragSource.removeListeners?.();
        if (dragSource.element) {
          (window.mxEvent as MxEventWithRelease).release(dragSource.element);
        }
      },
      element,
    });
  }

  function releaseDragSource(element: HTMLElement) {
    const index = dragSources.findIndex((ds) => ds.element === element);
    if (index === -1) return;
    dragSources[index]?.destroy();
    dragSources.splice(index, 1);
  }

  function destroyDragSources() {
    for (const ds of dragSources) {
      ds.destroy();
    }
    dragSources.length = 0;
  }

  return { bindDragSource, destroyDragSources };
}

// ─── 节点名生成 ──────────────────────────────────────────────────────────────

const nodeNameCounters: Record<string, number[]> = {};

export function generateNodeName(baseName: string): string {
  if (!nodeNameCounters[baseName]) {
    nodeNameCounters[baseName] = [];
  }
  const counters = nodeNameCounters[baseName];
  if (!counters) return baseName;
  let value = 0;
  if (counters.includes(0)) {
    value = (counters.at(-1) ?? 0) + 1;
  }
  counters.push(value);
  counters.sort((a, b) => a - b);
  return baseName + (value === 0 ? '' : String(value));
}

export function removeNodeName(baseName: string, index: number) {
  const counters = nodeNameCounters[baseName];
  if (counters) {
    const idx = counters.indexOf(index);
    if (idx !== -1) counters.splice(idx, 1);
  }
}

function splitNodeName(name: string) {
  const nr = name.match(/\d+$/g);
  return {
    baseName: name.replaceAll(/\d+$/g, ''),
    index: nr ? Number(nr[0]) : 0,
  };
}

export function renameNodeName(oldName: string, newName: string) {
  if (!oldName || !newName || oldName === newName) return;

  const oldParts = splitNodeName(oldName);
  const newParts = splitNodeName(newName);
  removeNodeName(oldParts.baseName, oldParts.index);

  if (!nodeNameCounters[newParts.baseName]) {
    nodeNameCounters[newParts.baseName] = [];
  }
  const counters = nodeNameCounters[newParts.baseName];
  if (!counters) return;
  if (!counters.includes(newParts.index)) {
    counters.push(newParts.index);
    counters.sort((a, b) => a - b);
  }
}

/**
 * 重建节点名计数器（从画布现有节点扫描）
 */
export function rebuildNodeNameCounters(graph: mxGraph) {
  for (const key of Object.keys(nodeNameCounters)) {
    Reflect.deleteProperty(nodeNameCounters, key);
  }

  const root = graph.getModel().getRoot();
  if (!root) return;

  const childCount = graph.getModel().getChildCount(root);
  for (let i = 0; i < childCount; i++) {
    const layer = graph.getModel().getChildAt(root, i);
    const children = graph.getModel().getChildren(layer);
    if (!children) continue;
    for (const cell of children) {
      if (cell.vertex) {
        const title = cell.getAttribute('title') ?? '';
        const nr = title.match(/\d+$/g);
        const baseName = title.replaceAll(/\d+$/g, '');
        if (baseName) {
          if (!nodeNameCounters[baseName]) {
            nodeNameCounters[baseName] = [];
          }
          const counters = nodeNameCounters[baseName];
          if (!counters) continue;
          const value = nr ? Number(nr[0]) : 0;
          counters.push(value);
          counters.sort((a, b) => a - b);
        }
      }
    }
  }
}
