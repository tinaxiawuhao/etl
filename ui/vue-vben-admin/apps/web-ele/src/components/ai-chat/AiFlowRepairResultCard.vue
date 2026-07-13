<script lang="ts" setup>
import type {
  FlowPlanConfigTaskPayload,
  FlowRepairPlanPayload,
  FlowRepairResultPayload,
  FlowValidationReportPayload,
  NodeFormPatchBundlePayload,
  NodeFormPatchSuggestionItem,
} from './types';

import { computed, reactive } from 'vue';

import { ElButton, ElCheckbox, ElTag } from 'element-plus';

defineOptions({ name: 'AiFlowRepairResultCard' });

const props = defineProps<{
  disabled?: boolean;
  payload: FlowRepairResultPayload;
}>();

const emit = defineEmits<{
  applyNodeFormPatch: [task: FlowPlanConfigTaskPayload];
  confirmNodeFormPatch: [bundle: NodeFormPatchBundlePayload];
  openNodeForm: [nodeId: string];
}>();

const updatedTaskCount = computed(() => props.payload.updatedTasks?.length ?? 0);
const patchCount = computed(() => props.payload.nodeFormPatches?.length ?? 0);
const finalReport = computed(() => props.payload.finalReport);
const nextPlan = computed(() => props.payload.postRepairPlan ?? props.payload.plan);
const pendingPatchBundles = computed(() => props.payload.nodeFormPatches ?? []);
const confirmedPatchTasks = computed(() =>
  (props.payload.updatedTasks ?? []).filter((task) => task.confirmedNodeFormPatch),
);
const selectedSuggestionKeys = reactive<Record<string, string[]>>({});
const visibleIssues = computed(() => finalReport.value?.issues?.slice(0, 3) ?? []);
const visibleActions = computed(() => nextPlan.value?.actions?.slice(0, 3) ?? []);
const executionCount = computed(
  () =>
    (props.payload.executionResults?.length ?? 0) +
    (props.payload.postExecutionResults?.length ?? 0),
);

function reportStatus(report?: FlowValidationReportPayload) {
  if (!report) return '未校验';
  return report.success ? '校验通过' : '仍需处理';
}

function reportTagType(report?: FlowValidationReportPayload) {
  if (!report) return 'info';
  return report.success ? 'success' : 'warning';
}

function issueCount(report?: FlowValidationReportPayload) {
  return report?.issues?.length ?? 0;
}

function planStatus(plan?: FlowRepairPlanPayload) {
  if (!plan) return '无后续动作';
  if (plan.blocked) return '等待确认';
  const actions = plan.actions?.length ?? 0;
  return actions > 0 ? `${actions} 个后续动作` : '无阻塞动作';
}

function planTagType(plan?: FlowRepairPlanPayload) {
  if (!plan) return 'info';
  return plan.blocked ? 'warning' : 'success';
}

function patchTitle(bundle: NodeFormPatchBundlePayload) {
  return bundle.componentType || bundle.nodeId || '节点表单建议';
}

function suggestionCount(value?: { suggestions?: unknown[] }) {
  return value?.suggestions?.length ?? 0;
}

function issueTitle(issue: FlowValidationReportPayload['issues'][number]) {
  return issue.message || issue.code || '校验问题';
}

function actionTitle(action: FlowRepairPlanPayload['actions'][number]) {
  return action.reason || action.actionType || '后续动作';
}

function bundleKey(bundle: Pick<NodeFormPatchBundlePayload, 'actionType' | 'nodeId' | 'toolName'>) {
  return `${bundle.nodeId}-${bundle.actionType ?? ''}-${bundle.toolName ?? ''}`;
}

function suggestionKey(suggestion: NodeFormPatchSuggestionItem, index: number) {
  return `${suggestion.targetPath || suggestion.title || 'suggestion'}:${index}`;
}

function allSuggestionKeys(value?: { suggestions?: NodeFormPatchSuggestionItem[] }) {
  return (value?.suggestions ?? []).map((suggestion, index) =>
    suggestionKey(suggestion, index),
  );
}

function selectedKeysFor(bundle: NodeFormPatchBundlePayload) {
  const key = bundleKey(bundle);
  if (!selectedSuggestionKeys[key]) {
    selectedSuggestionKeys[key] = allSuggestionKeys(bundle);
  }
  return selectedSuggestionKeys[key];
}

function toggleSuggestion(
  bundle: NodeFormPatchBundlePayload,
  suggestion: NodeFormPatchSuggestionItem,
  index: number,
  checked: boolean,
) {
  const key = bundleKey(bundle);
  const current = new Set(selectedKeysFor(bundle));
  const itemKey = suggestionKey(suggestion, index);
  if (checked) {
    current.add(itemKey);
  } else {
    current.delete(itemKey);
  }
  selectedSuggestionKeys[key] = [...current];
}

function selectedSuggestions(bundle: NodeFormPatchBundlePayload) {
  const selected = new Set(selectedKeysFor(bundle));
  return (bundle.suggestions ?? []).filter((suggestion, index) =>
    selected.has(suggestionKey(suggestion, index)),
  );
}

function confirmSelectedNodeFormPatch(bundle: NodeFormPatchBundlePayload) {
  emit('confirmNodeFormPatch', {
    ...bundle,
    suggestions: selectedSuggestions(bundle),
  });
}

function formatPatchValue(value: unknown) {
  if (value == null) return '空值';
  if (typeof value === 'string') return value;
  if (typeof value === 'number' || typeof value === 'boolean') return String(value);
  try {
    return JSON.stringify(value);
  } catch {
    return String(value);
  }
}

function patchDiffRows(value?: { suggestions?: NodeFormPatchBundlePayload['suggestions'] }) {
  return (value?.suggestions ?? []).slice(0, 3).map((suggestion, index) => ({
    explanation: suggestion.explanation,
    index,
    key: suggestionKey(suggestion, index),
    suggestion,
    targetPath: suggestion.targetPath,
    title: suggestion.title || suggestion.targetPath,
    value: formatPatchValue(suggestion.value),
  }));
}
</script>

<template>
  <div class="flow-repair-card">
    <div class="flex items-start justify-between gap-2">
      <div class="min-w-0">
        <div class="text-foreground text-sm font-medium">流程配置修复结果</div>
        <div class="text-muted-foreground mt-1 text-xs">
          已更新 {{ updatedTaskCount }} 个节点任务，执行 {{ executionCount }} 个修复动作
        </div>
      </div>
      <ElTag :type="reportTagType(finalReport)" effect="plain" size="small">
        {{ reportStatus(finalReport) }}
      </ElTag>
    </div>

    <div class="mt-3 grid gap-2 text-xs">
      <div class="flow-repair-row">
        <span class="text-muted-foreground">最终校验</span>
        <span>
          {{ finalReport?.configuredCount ?? 0 }}/{{ finalReport?.taskCount ?? 0 }} 节点已配置，
          {{ issueCount(finalReport) }} 个问题
        </span>
      </div>
      <div class="flow-repair-row">
        <span class="text-muted-foreground">后续计划</span>
        <ElTag :type="planTagType(nextPlan)" effect="plain" size="small">
          {{ planStatus(nextPlan) }}
        </ElTag>
      </div>
      <div class="flow-repair-row">
        <span class="text-muted-foreground">表单建议</span>
        <span>{{ patchCount }} 个节点 patch</span>
      </div>
    </div>

    <div
      v-if="nextPlan?.summary"
      class="text-muted-foreground mt-3 whitespace-pre-wrap text-xs"
    >
      {{ nextPlan.summary }}
    </div>

    <div v-if="visibleIssues.length || visibleActions.length" class="decision-list">
      <div class="text-muted-foreground text-xs">决策明细</div>
      <div v-if="visibleIssues.length" class="decision-section">
        <div class="decision-section-title">剩余问题</div>
        <div
          v-for="issue in visibleIssues"
          :key="`${issue.nodeId}-${issue.code}-${issue.message}`"
          class="decision-row"
        >
          <span class="decision-node">{{ issue.nodeId || issue.componentType || '全局' }}</span>
          <span class="decision-text">{{ issueTitle(issue) }}</span>
        </div>
      </div>
      <div v-if="visibleActions.length" class="decision-section">
        <div class="decision-section-title">后续动作</div>
        <div
          v-for="action in visibleActions"
          :key="`${action.nodeId}-${action.actionType}-${action.reason}`"
          class="decision-row"
        >
          <span class="decision-node">{{ action.nodeId || action.componentType || '全局' }}</span>
          <span class="decision-text">{{ actionTitle(action) }}</span>
        </div>
      </div>
    </div>

    <div v-if="pendingPatchBundles.length" class="mt-3 space-y-2">
      <div class="text-muted-foreground text-xs">待确认表单建议</div>
      <div
        v-for="bundle in pendingPatchBundles"
        :key="`${bundle.nodeId}-${bundle.actionType}-${bundle.toolName}`"
        class="patch-action"
      >
        <div class="min-w-0">
          <div class="truncate text-xs font-medium">
            {{ bundle.nodeId }} · {{ patchTitle(bundle) }}
          </div>
          <div class="text-muted-foreground mt-1 truncate text-xs">
            {{ suggestionCount(bundle) }} 条建议
          </div>
          <div v-if="patchDiffRows(bundle).length" class="patch-diff-list">
            <div class="text-muted-foreground mb-1 text-xs">字段变更</div>
            <div
              v-for="row in patchDiffRows(bundle)"
              :key="`${bundle.nodeId}-${row.targetPath}`"
              class="patch-diff-row"
            >
              <ElCheckbox
                :model-value="selectedKeysFor(bundle).includes(row.key)"
                :disabled="disabled"
                @change="(checked) => toggleSuggestion(bundle, row.suggestion, row.index, Boolean(checked))"
              />
              <span class="patch-diff-path">{{ row.title || row.targetPath }}</span>
              <span class="patch-diff-value">{{ row.value }}</span>
            </div>
          </div>
        </div>
        <ElButton
          :disabled="disabled || selectedSuggestions(bundle).length === 0"
          size="small"
          type="primary"
          @click="confirmSelectedNodeFormPatch(bundle)"
        >
          确认选中
        </ElButton>
        <ElButton
          :disabled="disabled"
          size="small"
          @click="emit('openNodeForm', bundle.nodeId)"
        >
          打开表单
        </ElButton>
      </div>
    </div>

    <div v-if="confirmedPatchTasks.length" class="mt-3 space-y-2">
      <div class="text-muted-foreground text-xs">待应用表单建议</div>
      <div
        v-for="task in confirmedPatchTasks"
        :key="`${task.nodeId}-confirmed-patch`"
        class="patch-action"
      >
        <div class="min-w-0">
          <div class="truncate text-xs font-medium">
            {{ task.nodeName || task.nodeId }}
          </div>
          <div class="text-muted-foreground mt-1 truncate text-xs">
            {{ suggestionCount(task.confirmedNodeFormPatch) }} 条建议
          </div>
          <div
            v-if="patchDiffRows(task.confirmedNodeFormPatch).length"
            class="patch-diff-list"
          >
            <div class="text-muted-foreground mb-1 text-xs">字段变更</div>
            <div
              v-for="row in patchDiffRows(task.confirmedNodeFormPatch)"
              :key="`${task.nodeId}-${row.targetPath}`"
              class="patch-diff-row"
            >
              <span class="patch-diff-path">{{ row.title || row.targetPath }}</span>
              <span class="patch-diff-value">{{ row.value }}</span>
            </div>
          </div>
        </div>
        <ElButton
          :disabled="disabled"
          size="small"
          type="primary"
          @click="emit('applyNodeFormPatch', task)"
        >
          应用
        </ElButton>
        <ElButton
          :disabled="disabled"
          size="small"
          @click="emit('openNodeForm', task.nodeId)"
        >
          打开表单
        </ElButton>
      </div>
    </div>
  </div>
</template>

<style scoped>
.flow-repair-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.flow-repair-row {
  display: flex;
  min-height: 26px;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.patch-action {
  display: flex;
  min-height: 44px;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 8px;
  border: 1px solid hsl(var(--border));
  border-radius: 6px;
  background: hsl(var(--muted));
}

.patch-diff-list {
  display: grid;
  gap: 4px;
  margin-top: 8px;
}

.patch-diff-row {
  display: grid;
  grid-template-columns: 18px minmax(80px, 0.45fr) minmax(120px, 1fr);
  gap: 8px;
  align-items: start;
  max-width: 100%;
  font-size: 12px;
}

.patch-diff-path,
.patch-diff-value {
  min-width: 0;
  overflow: hidden;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.patch-diff-path {
  color: hsl(var(--muted-foreground));
}

.patch-diff-value {
  color: hsl(var(--foreground));
}

.decision-list {
  display: grid;
  gap: 8px;
  margin-top: 12px;
}

.decision-section {
  display: grid;
  gap: 4px;
}

.decision-section-title {
  font-size: 12px;
  font-weight: 500;
  color: hsl(var(--foreground));
}

.decision-row {
  display: grid;
  grid-template-columns: minmax(64px, 0.35fr) minmax(120px, 1fr);
  gap: 8px;
  align-items: start;
  font-size: 12px;
}

.decision-node,
.decision-text {
  min-width: 0;
  overflow: hidden;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.decision-node {
  color: hsl(var(--muted-foreground));
}

.decision-text {
  color: hsl(var(--foreground));
}
</style>
