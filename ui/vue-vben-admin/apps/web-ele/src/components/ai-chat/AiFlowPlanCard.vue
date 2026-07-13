<script lang="ts" setup>
import type { FlowPlanEdge, FlowPlanPayload, FlowPlanStep, FlowPlanWarning } from './types';

import { computed } from 'vue';

import { ElAlert, ElTag } from 'element-plus';

defineOptions({ name: 'AiFlowPlanCard' });

const props = defineProps<{
  payload: FlowPlanPayload;
}>();

const warnings = computed<FlowPlanWarning[]>(() => props.payload.warnings ?? []);

const steps = computed<FlowPlanStep[]>(() => {
  if (props.payload.steps?.length) {
    return props.payload.steps;
  }
  return (props.payload.components ?? []).map((component, index) => ({
    components: [component],
    id: `component_${index + 1}`,
    status: 'inferred',
    title:
      component.name ||
      component.componentName ||
      component.purpose ||
      component.componentType,
  }));
});

const hasEdges = computed(() => Boolean(props.payload.edges?.length));
const flowSuggestion = computed(() => compactText(props.payload.reason));
const linearEdgeSteps = computed(() => buildLinearEdgeSteps(props.payload.edges));
const isLinearEdgeFlow = computed(
  () =>
    Boolean(props.payload.edges?.length) &&
    linearEdgeSteps.value.length === (props.payload.edges?.length ?? 0) + 1,
);
const stepDescriptions = computed(() =>
  steps.value
    .map((step, index) => {
      const title = step.title || stepId(step, index);
      const description = (step.components ?? [])
        .map(componentLabel)
        .filter(Boolean)
        .join('、');
      return { description, title };
    })
    .filter((item) => item.description),
);

function stepId(step: FlowPlanStep, index: number) {
  return step.id || `step_${index + 1}`;
}

function stepById(id: string) {
  return steps.value.find((step, index) => stepId(step, index) === id);
}

function buildLinearEdgeSteps(edges?: FlowPlanEdge[]) {
  if (!edges?.length) {
    return [];
  }
  const outgoing = new Map<string, string>();
  const incoming = new Map<string, string>();
  for (const edge of edges) {
    if (outgoing.has(edge.from) || incoming.has(edge.to)) {
      return [];
    }
    outgoing.set(edge.from, edge.to);
    incoming.set(edge.to, edge.from);
  }
  const start = edges.map((edge) => edge.from).find((id) => !incoming.has(id));
  if (!start) {
    return [];
  }
  const path = [start];
  const seen = new Set(path);
  let current = start;
  while (outgoing.has(current)) {
    const next = outgoing.get(current)!;
    if (seen.has(next)) {
      return [];
    }
    path.push(next);
    seen.add(next);
    current = next;
  }
  return path;
}

function statusText(status?: string) {
  if (status === 'confirmed') return '已明确';
  if (status === 'needs_clarification') return '待确认';
  return 'AI推断';
}

function statusType(status?: string) {
  if (status === 'confirmed') return 'success';
  if (status === 'needs_clarification') return 'warning';
  return 'info';
}

function compactText(text?: string) {
  const value = String(text || '').replace(/\s+/g, ' ').trim();
  if (!value) return '';
  return value.length > 80 ? `${value.slice(0, 80)}...` : value;
}

function componentLabel(component: {
  componentName?: string;
  componentType: string;
  name?: string;
  purpose?: string;
}) {
  return (
    component.purpose ||
    component.name ||
    component.componentName ||
    component.componentType
  );
}
</script>

<template>
  <div class="flow-plan-card">
    <div class="flex items-start justify-between gap-2">
      <div class="min-w-0">
        <div class="text-foreground text-sm font-medium">AI 规划草图</div>
        <div v-if="flowSuggestion" class="text-muted-foreground mt-1 text-xs">
          流程建议：{{ flowSuggestion }}
        </div>
      </div>
      <ElTag effect="plain" size="small">
        {{ payload.shellCategory === 'job' ? '作业' : '转换' }}
      </ElTag>
    </div>

    <div
      v-if="hasEdges && isLinearEdgeFlow"
      class="mt-3 flex flex-wrap items-center gap-2"
    >
      <template v-for="(id, index) in linearEdgeSteps" :key="id">
        <span class="node-chip">{{ stepById(id)?.title || id }}</span>
        <span v-if="index < linearEdgeSteps.length - 1" class="arrow">→</span>
      </template>
    </div>

    <div v-else-if="hasEdges" class="mt-3 flex flex-col gap-2">
      <div
        v-for="(edge, index) in payload.edges"
        :key="`${edge.from}-${edge.to}-${index}`"
        class="edge-row"
      >
        <span class="node-chip">{{ stepById(edge.from)?.title || edge.from }}</span>
        <span class="arrow">→</span>
        <span class="node-chip">{{ stepById(edge.to)?.title || edge.to }}</span>
        <span v-if="edge.label" class="text-muted-foreground text-xs">
          {{ edge.label }}
        </span>
      </div>
    </div>

    <div v-else class="mt-3 flex flex-wrap items-center gap-2">
      <template v-for="(step, index) in steps" :key="stepId(step, index)">
        <div class="node-chip">
          <span class="truncate">{{ step.title }}</span>
          <ElTag
            :type="statusType(step.status)"
            effect="plain"
            size="small"
          >
            {{ statusText(step.status) }}
          </ElTag>
        </div>
        <span v-if="index < steps.length - 1" class="arrow">→</span>
      </template>
    </div>

    <div v-if="stepDescriptions.length" class="mt-3">
      <div class="text-muted-foreground mb-1 text-xs">节点说明</div>
      <div class="flex flex-col gap-1 text-xs">
        <div
          v-for="item in stepDescriptions"
          :key="item.title"
          class="text-muted-foreground"
        >
          <span class="text-foreground">{{ item.title }}：</span>
          <span>{{ item.description }}</span>
        </div>
      </div>
    </div>

    <ElAlert
      v-for="(warning, index) in warnings"
      :key="index"
      :title="warning.message"
      type="warning"
      :closable="false"
      show-icon
      class="mt-2"
    />
  </div>
</template>

<style scoped>
.flow-plan-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.node-chip {
  display: inline-flex;
  max-width: 220px;
  min-height: 30px;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border: 1px solid hsl(var(--border));
  border-radius: 6px;
  background: hsl(var(--muted));
}

.edge-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.arrow {
  color: hsl(var(--muted-foreground));
}
</style>
