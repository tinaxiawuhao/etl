<script lang="ts" setup>
import type { LineageGraph } from '#/api/lineage';

import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import * as echarts from 'echarts/core';
import { GraphChart } from 'echarts/charts';
import {
  GridComponent,
  LegendComponent,
  TooltipComponent,
} from 'echarts/components';
import { CanvasRenderer } from 'echarts/renderers';

echarts.use([
  CanvasRenderer,
  GraphChart,
  GridComponent,
  LegendComponent,
  TooltipComponent,
]);

const props = defineProps<{
  graph?: LineageGraph | null;
}>();

const emit = defineEmits<{
  nodeClick: [id: string];
}>();

const chartRef = ref<HTMLDivElement | null>(null);
let chart: echarts.ECharts | null = null;

const empty = computed(() => !props.graph || props.graph.nodes.length === 0);

function disposeChart() {
  chart?.dispose();
  chart = null;
}

function colorByType(type?: string) {
  switch (type) {
    case 'DATABASE_TABLE': {
      return '#2563eb';
    }
    case 'FILE': {
      return '#0891b2';
    }
    case 'KAFKA_TOPIC':
    case 'JMS_DESTINATION': {
      return '#7c3aed';
    }
    case 'MONGODB_COLLECTION':
    case 'ES_INDEX': {
      return '#059669';
    }
    default: {
      return '#64748b';
    }
  }
}

function renderChart() {
  if (empty.value) {
    disposeChart();
    return;
  }
  if (!chartRef.value) return;
  if (chart && chart.getDom() !== chartRef.value) {
    disposeChart();
  }
  chart = chart || echarts.init(chartRef.value);
  const nodes = props.graph!.nodes.map((node) => ({
    id: node.id,
    itemStyle: { color: colorByType(node.type) },
    label: { show: true },
    name: node.name || node.id,
    symbolSize: 44,
    value: node.type,
  }));
  const links = props.graph!.edges.map((edge) => ({
    label: { formatter: edge.label || '', show: Boolean(edge.label) },
    source: edge.source,
    target: edge.target,
  }));
  chart.setOption({
    animationDuration: 300,
    series: [
      {
        data: nodes,
        edgeLabel: { color: '#475569', fontSize: 11 },
        edgeSymbol: ['none', 'arrow'],
        edgeSymbolSize: [0, 8],
        force: {
          edgeLength: 150,
          repulsion: 420,
        },
        label: {
          color: '#0f172a',
          fontSize: 12,
          overflow: 'truncate',
          width: 120,
        },
        lineStyle: {
          color: '#94a3b8',
          curveness: 0.08,
          width: 1.5,
        },
        links,
        roam: true,
        type: 'graph',
        layout: 'force',
      },
    ],
    tooltip: {
      formatter(params: any) {
        return params.data?.value
          ? `${params.name}<br />${params.data.value}`
          : params.name;
      },
    },
  }, true);
  chart.off('click');
  chart.on('click', (params: any) => {
    if (params.dataType === 'node' && params.data?.id) {
      emit('nodeClick', params.data.id);
    }
  });
}

function resizeChart() {
  chart?.resize();
}

watch(
  () => props.graph,
  async () => {
    await nextTick();
    renderChart();
  },
  { deep: true },
);

onMounted(() => {
  renderChart();
  window.addEventListener('resize', resizeChart);
});

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeChart);
  disposeChart();
});
</script>

<template>
  <div class="h-full min-h-[420px]">
    <div
      v-if="empty"
      class="flex h-full min-h-[420px] flex-col items-center justify-center gap-3 text-slate-500"
    >
      <IconifyIcon icon="lucide:network" class="text-4xl" />
      <span>暂无血缘图数据</span>
    </div>
    <div v-else ref="chartRef" class="h-full min-h-[420px] w-full"></div>
  </div>
</template>
