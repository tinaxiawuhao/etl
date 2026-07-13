<script lang="ts" setup>
import type {
  FlowConfigurationPayload,
  FlowPlanConfigTaskPayload,
  FlowRepairActionPayload,
  FlowRepairPlanPayload,
  FlowValidationReportPayload,
} from './types';

import { computed } from 'vue';

import { ElButton, ElTag } from 'element-plus';

defineOptions({ name: 'AiFlowConfigurationCard' });

const props = defineProps<{
  disabled?: boolean;
  payload: FlowConfigurationPayload;
}>();

const emit = defineEmits<{
  resolveResource: [action: FlowRepairActionPayload, resourceKey: string, value: unknown];
}>();

const tasks = computed(() => props.payload.configTasks ?? []);
const report = computed(() => props.payload.flowValidationReport);
const repairPlan = computed(() => props.payload.flowRepairPlan);
const patchCount = computed(() => props.payload.nodeFormPatches?.length ?? 0);
const visibleTasks = computed(() => tasks.value.slice(0, 4));
const remainingTaskCount = computed(() =>
  Math.max(tasks.value.length - visibleTasks.value.length, 0),
);
const resourceActions = computed(() =>
  (repairPlan.value?.actions ?? [])
    .filter((action) => action.actionType === 'resolve_resource_ambiguity')
    .flatMap((action) =>
      Object.entries(candidateResources(action)).flatMap(([resourceKey, candidates]) =>
        candidates.map((candidate) => ({ action, candidate, resourceKey })),
      ),
    ),
);

function taskName(task: FlowPlanConfigTaskPayload) {
  return task.nodeName || task.stepTitle || task.nodeId || task.componentType || '待配置节点';
}

function stateText(state?: Record<string, unknown>) {
  const status = String(state?.status || state?.state || '').trim();
  if (status === 'ready' || status === 'configured') return '已就绪';
  if (status === 'blocked' || status === 'missing') return '待确认';
  if (status === 'unplanned') return '待治理';
  return status || '待配置';
}

function stateTagType(state?: Record<string, unknown>) {
  const status = String(state?.status || state?.state || '').trim();
  if (status === 'ready' || status === 'configured') return 'success';
  if (status === 'blocked' || status === 'missing') return 'warning';
  return 'info';
}

function reportStatusText(value?: FlowValidationReportPayload) {
  if (!value) return '未校验';
  return value.success ? '校验通过' : '仍需处理';
}

function reportTagType(value?: FlowValidationReportPayload) {
  if (!value) return 'info';
  return value.success ? 'success' : 'warning';
}

function issueCount(value?: FlowValidationReportPayload) {
  return value?.issues?.length ?? 0;
}

function planText(plan?: FlowRepairPlanPayload) {
  if (!plan) return '无修复计划';
  const count = plan.actions?.length ?? 0;
  if (plan.blocked) return count > 0 ? `${count} 个待确认动作` : '等待确认';
  return count > 0 ? `${count} 个可执行动作` : '无阻塞动作';
}

function planTagType(plan?: FlowRepairPlanPayload) {
  if (!plan) return 'info';
  return plan.blocked ? 'warning' : 'success';
}

function candidateResources(action: FlowRepairActionPayload) {
  const raw = action.payload?.candidateResources;
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    return {};
  }
  return Object.fromEntries(
    Object.entries(raw).map(([key, value]) => [
      key,
      Array.isArray(value) ? value : [value],
    ]),
  );
}

function candidateLabel(value: unknown) {
  if (value == null) return '空值';
  if (typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean') {
    return String(value);
  }
  if (typeof value === 'object') {
    const record = value as Record<string, unknown>;
    return String(
      record.label ||
        record.name ||
        record.title ||
        record.tableName ||
        record.value ||
        JSON.stringify(value),
    );
  }
  return String(value);
}
</script>

<template>
  <div class="flow-config-card">
    <div class="flex items-start justify-between gap-2">
      <div class="min-w-0">
        <div class="text-foreground text-sm font-medium">节点配置闭环</div>
        <div class="text-muted-foreground mt-1 text-xs">
          {{ tasks.length }} 个配置任务，{{ issueCount(report) }} 个校验问题
        </div>
      </div>
      <ElTag :type="reportTagType(report)" effect="plain" size="small">
        {{ reportStatusText(report) }}
      </ElTag>
    </div>

    <div v-if="visibleTasks.length" class="mt-3 space-y-2">
      <div
        v-for="task in visibleTasks"
        :key="task.nodeId"
        class="flow-config-task"
      >
        <div class="min-w-0">
          <div class="truncate text-xs font-medium">{{ taskName(task) }}</div>
          <div class="text-muted-foreground mt-1 truncate text-xs">
            {{ task.componentType || '未知组件' }}
          </div>
        </div>
        <ElTag
          :type="stateTagType(task.bindingState)"
          effect="plain"
          size="small"
        >
          {{ stateText(task.bindingState) }}
        </ElTag>
      </div>
      <div
        v-if="remainingTaskCount > 0"
        class="text-muted-foreground text-xs"
      >
        另有 {{ remainingTaskCount }} 个节点任务
      </div>
    </div>

    <div class="mt-3 grid gap-2 text-xs">
      <div class="flow-config-row">
        <span class="text-muted-foreground">修复计划</span>
        <ElTag :type="planTagType(repairPlan)" effect="plain" size="small">
          {{ planText(repairPlan) }}
        </ElTag>
      </div>
      <div class="flow-config-row">
        <span class="text-muted-foreground">表单建议</span>
        <span>{{ patchCount }} 个节点 patch</span>
      </div>
    </div>

    <div
      v-if="repairPlan?.summary"
      class="text-muted-foreground mt-3 whitespace-pre-wrap text-xs"
    >
      {{ repairPlan.summary }}
    </div>

    <div v-if="resourceActions.length" class="mt-3 space-y-2">
      <div class="text-muted-foreground text-xs">候选资源确认</div>
      <div
        v-for="item in resourceActions"
        :key="`${item.action.nodeId}-${item.resourceKey}-${candidateLabel(item.candidate)}`"
        class="resource-action"
      >
        <div class="min-w-0">
          <div class="truncate text-xs font-medium">
            {{ item.action.nodeId }} · {{ item.resourceKey }}
          </div>
          <div class="text-muted-foreground mt-1 truncate text-xs">
            {{ candidateLabel(item.candidate) }}
          </div>
        </div>
        <ElButton
          :disabled="disabled"
          size="small"
          type="primary"
          @click="emit('resolveResource', item.action, item.resourceKey, item.candidate)"
        >
          确认
        </ElButton>
      </div>
    </div>
  </div>
</template>

<style scoped>
.flow-config-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.flow-config-task {
  display: flex;
  min-height: 42px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px;
  border: 1px solid hsl(var(--border));
  border-radius: 6px;
  background: hsl(var(--muted));
}

.flow-config-row {
  display: flex;
  min-height: 26px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.resource-action {
  display: flex;
  min-height: 44px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px;
  border: 1px solid hsl(var(--border));
  border-radius: 6px;
  background: hsl(var(--muted));
}
</style>
