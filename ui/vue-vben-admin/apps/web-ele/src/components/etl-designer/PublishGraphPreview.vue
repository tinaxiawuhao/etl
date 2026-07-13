<script lang="ts" setup>
import { nextTick, ref, shallowRef, watch } from 'vue';

import { useGraphCanvas } from './composables/useGraphCanvas';
import { useGraphSerialize } from './composables/useGraphSerialize';

const props = defineProps<{
  content?: string;
}>();

const graphContainer = ref<HTMLElement | null>(null);
const outlineContainer = ref<HTMLElement | null>(null);
const errorMessage = ref('');

const { graph, isReady } = useGraphCanvas(graphContainer, outlineContainer);
const graphRef = shallowRef<mxGraph | null>(null);
const { importFromCompressedXml } = useGraphSerialize(graphRef);

watch(
  graph,
  (value) => {
    graphRef.value = value;
    if (value) {
      value.setEnabled(false);
      (value as any).setCellsLocked(true);
      value.setPanning(true);
      (value.panningHandler as any).useLeftButtonForPanning = true;
      renderContent();
    }
  },
  { immediate: true },
);

watch(
  () => props.content,
  () => renderContent(),
);

watch(isReady, () => renderContent());

function clearGraph(g: mxGraph) {
  const model = g.getModel();
  model.beginUpdate();
  try {
    const parent = g.getDefaultParent();
    const children = (g as any).getChildCells(parent, true, true);
    if (children.length > 0) {
      g.removeCells(children, true);
    }
  } finally {
    model.endUpdate();
  }
}

function fitGraph(g: mxGraph) {
  const bounds = g.getGraphBounds();
  const container = graphContainer.value;
  if (!container || bounds.width <= 0 || bounds.height <= 0) return;

  const widthScale = (container.clientWidth - 32) / bounds.width;
  const heightScale = (container.clientHeight - 32) / bounds.height;
  const scale = Math.min(1, Math.max(0.25, Math.min(widthScale, heightScale)));
  g.getView().setScale(scale);
  (g as any).center(true, true, 0.5, 0.5);
}

async function renderContent() {
  const g = graph.value;
  if (!g || !props.content) {
    return;
  }
  errorMessage.value = '';
  try {
    clearGraph(g);
    importFromCompressedXml(props.content);
    await nextTick();
    fitGraph(g);
  } catch {
    errorMessage.value = '图形预览加载失败';
  }
}
</script>

<template>
  <div class="preview-shell">
    <div ref="graphContainer" class="graph-container">
      <div v-if="!content" class="empty-preview">
        选择依赖版本后显示图形预览
      </div>
      <div v-else-if="errorMessage" class="empty-preview text-red-500">
        {{ errorMessage }}
      </div>
    </div>
    <div ref="outlineContainer" class="outline-container"></div>
  </div>
</template>

<style scoped>
.preview-shell {
  position: relative;
  min-height: 460px;
  overflow: hidden;
  border: 1px solid var(--el-border-color-light);
  border-radius: 8px;
  background: linear-gradient(#f8fafc 23px, transparent 24px),
    linear-gradient(90deg, #f8fafc 23px, transparent 24px);
  background-color: #fff;
  background-size: 24px 24px;
}

.graph-container {
  width: 100%;
  height: 460px;
  overflow: hidden;
  cursor: grab;
}

.outline-container {
  position: absolute;
  right: 8px;
  bottom: 8px;
  z-index: 1;
  width: 128px;
  height: 80px;
  overflow: hidden;
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  background: rgb(255 255 255 / 78%);
}

.empty-preview {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  font-size: 13px;
  pointer-events: none;
}
</style>
