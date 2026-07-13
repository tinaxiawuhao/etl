<script lang="ts" setup>
import type { ToolbarItem } from './types';

import type { ShallowRef } from 'vue';

/**
 * ETL Designer — 组件中心面板
 *
 * 左侧组件面板，展示当前 Shell 类型（Job/Transform）的所有可用组件。
 * 支持搜索过滤、拖拽到画布（使用 mxGraph 原生 mxUtils.makeDraggable）。
 *
 * 旧框架用 Quasar QMenu + mxUtils.makeDraggable() 实现，
 * 新框架延续此方案以保持拖拽预览、辅助线吸附和边缘自动滚动效果。
 */
import { computed, inject, nextTick, onBeforeUnmount, ref, watch } from 'vue';

import { ElInput, ElScrollbar } from 'element-plus';

import { useDragDrop } from './composables';
import { CATEGORY_NAMES, toolbarConfig } from './toolbar-config';

interface Props {
  /** Shell 类别: '1' = Job, '2' = Transform */
  shellCategory: string;
}

const props = defineProps<Props>();

// 注入画布实例（由 EtlCanvas 提供）
const graph = inject<ShallowRef<mxGraph | null>>('etl-graph');

const searchText = ref('');

/** 当前类别的 toolbar 配置 */
const currentToolbar = computed((): Record<string, ToolbarItem[]> => {
  return props.shellCategory === '1'
    ? toolbarConfig.job
    : toolbarConfig.transform;
});

/** 带搜索过滤的分类列表 */
const filteredCategories = computed(() => {
  const query = searchText.value.trim().toLowerCase();
  const result: {
    category: string;
    categoryName: string;
    items: ToolbarItem[];
  }[] = [];

  for (const [catKey, items] of Object.entries(currentToolbar.value)) {
    const categoryName = CATEGORY_NAMES[catKey] ?? catKey;
    const filtered = query
      ? items.filter(
          (item) =>
            item.name.toLowerCase().includes(query) ||
            item.type.toLowerCase().includes(query),
        )
      : items;
    if (filtered.length > 0) {
      result.push({ category: catKey, categoryName, items: filtered });
    }
  }
  return result;
});

// ─── 拖拽（mxUtils.makeDraggable） ────────────────────────────────────────────

const { bindDragSource, destroyDragSources } = useDragDrop(graph!);
let bindVersion = 0;

/** 存储每个组件类型对应的 DOM 元素引用 */
const stepElements = new Map<string, HTMLElement>();

/** 绑定步骤项 DOM 引用；el 为 null 时清理已卸载的元素 */
function setStepItemRef(el: any, type: string) {
  if (el && el.$el) {
    stepElements.set(type, el.$el as HTMLElement);
  } else if (el instanceof HTMLElement) {
    stepElements.set(type, el);
  } else {
    // Vue 卸载该元素时，清理 stale 引用
    stepElements.delete(type);
  }
}

/** 当 graph 就绪且列表渲染完成后，绑定拖拽源 */
watch([() => graph?.value, filteredCategories], ([graphVal]) => {
  const version = ++bindVersion;
  destroyDragSources();
  if (!graphVal) return;
  // 等待 Vue DOM 更新完成后再绑定拖拽源，
  // 确保 :ref 回调已将新元素写入 stepElements
  nextTick(() => {
    if (version !== bindVersion) return;
    for (const cat of filteredCategories.value) {
      for (const item of cat.items) {
        const element = stepElements.get(item.type);
        if (element) {
          bindDragSource(element, item.type, item.name);
        }
      }
    }
  });
});

onBeforeUnmount(() => {
  bindVersion++;
  destroyDragSources();
  stepElements.clear();
});
</script>

<template>
  <div class="flex h-full flex-col">
    <!-- 搜索框 -->
    <div class="flex-shrink-0 border-b border-gray-200 p-2">
      <ElInput
        v-model="searchText"
        clearable
        placeholder="搜索步骤..."
        size="small"
      />
    </div>

    <!-- 步骤列表 -->
    <ElScrollbar class="flex-1">
      <div class="p-1">
        <div v-for="cat in filteredCategories" :key="cat.category" class="mb-2">
          <!-- 分类标题 -->
          <div class="mb-1 px-2 py-1 text-xs font-semibold text-gray-500">
            {{ cat.categoryName }}
          </div>

          <!-- 步骤项 -->
          <div
            v-for="item in cat.items"
            :key="item.type"
            :ref="(el) => setStepItemRef(el, item.type)"
            class="step-item flex w-full cursor-grab items-center gap-2 rounded px-2 py-1.5 transition-colors hover:bg-blue-50 active:cursor-grabbing"
          >
            <!-- 图标 -->
            <img
              :alt="item.name"
              :src="item.icon"
              class="pointer-events-none h-6 w-6 flex-shrink-0"
              draggable="false"
              loading="lazy"
            />
            <!-- 名称 -->
            <span
              class="pointer-events-none min-w-0 flex-1 truncate text-xs text-gray-700"
            >
              {{ item.name }}
            </span>
          </div>
        </div>
      </div>
    </ElScrollbar>
  </div>
</template>

<style scoped>
.step-item {
  user-select: none;
}

.step-item:active {
  opacity: 0.6;
}
</style>
