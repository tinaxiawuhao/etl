<script lang="ts" setup>
import type { ShallowRef } from 'vue';
import type {
  FormSuggestionItem,
  AiNodeChatContext,
  FlowPlanPayload,
} from '#/components/ai-chat/types';
import type { ShellContext, StepFormResult, StepNode } from './types';

/**
 * ETL Designer — 组件编辑对话框 (mxGraph 版)
 *
 * 双击画布节点时打开对应组件的编辑表单。
 * 旧框架用 q-dialog + Vuex (mxCellForm/preNodes/nextNodes)，
 * 新框架用 ElDialog + Props 传递 + defineExpose，无需全局状态。
 *
 * mxGraph Cell API：
 * - cell.style → 字符串，如 "TableInputMeta;shape=label;align=center;"
 * - cell.getAttribute('title') → 组件标题
 * - cell.getAttribute('form') → JSON 序列化的表单数据
 * - cell.value → XML Element (data 元素)
 */
import { computed, inject, nextTick, onBeforeUnmount, provide, ref, shallowRef, watch } from 'vue';

import { Bot } from '@vben/icons';

import { ElButton, ElDialog, ElForm, ElMessage, ElMessageBox } from 'element-plus';

import AiChatPanel from '#/components/ai-chat/AiChatPanel.vue';
import { useAiChat } from '#/components/ai-chat/useAiChat';
import { saveNodeFormContextApi } from '#/api/ai-chat';
import { fetchAiStatusApi } from '#/api/config';

import { applyStepFormResultToCell } from './composables/cellProperties';
import {
  STEP_FIELD_PREVIEW_CONTEXT,
  type StepFieldsById,
} from './composables/stepFieldContext';
import { fetchStepFieldsPreview } from './composables/useStepFieldPreview';
import { getStepComponent } from './component-registry';
import { buildStepComponentProps } from './componentProps';

interface Props {
  /** Shell 上下文 */
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const emit = defineEmits<{
  close: [];
  saved: [cell: mxCell, formData: Record<string, any>];
}>();

// 注入画布实例（由 EtlCanvas 提供）
const graph = inject<ShallowRef<mxGraph | null>>('etl-graph');
const exportToCompressedXml = inject<() => string>(
  'etl-export-compressed-xml',
  () => '',
);

const visible = ref(false);
const title = ref('');
const stepType = ref('');
const stepId = ref<number | string>('');
const shellCategory = ref(props.shellContext?.category ?? '');
const fieldsByStep = ref<StepFieldsById>({});
const fieldsLoaded = ref(false);
const fieldsLoading = ref(false);
const formData = ref<Record<string, any>>({});
const previousSteps = ref<StepNode[]>([]);
const nextSteps = ref<StepNode[]>([]);
const isNewStep = ref(false);
const cellRef = ref<mxCell | null>(null);
const aiCollapsed = ref(true);
const aiConfigured = ref(true);
const sessionManager = useAiChat();
let fieldRequestSequence = 0;

provide(STEP_FIELD_PREVIEW_CONTEXT, {
  category: shellCategory,
  fieldsByStep,
  loaded: fieldsLoaded,
  loading: fieldsLoading,
  stepId,
});

/** 当前步骤的 Vue 组件（从注册表动态加载） */
const currentComponent = computed(() => {
  return stepType.value ? getStepComponent(stepType.value) : null;
});
const currentComponentProps = computed(() =>
  buildStepComponentProps(stepType.value, {
    formData: formData.value,
    nextSteps: nextSteps.value,
    previousSteps: previousSteps.value,
    shellContext: props.shellContext,
  }),
);
function findComponentForNode(
  flowPlan: FlowPlanPayload | null | undefined,
  nodeId: number | string | undefined,
) {
  if (!flowPlan?.components || !nodeId) return null;
  return flowPlan.components.find(
    (c) => c.id === String(nodeId) || c.name === title.value,
  ) ?? null;
}

function buildFlowPlanContext(
  flowPlan: FlowPlanPayload | null | undefined,
  matchedComponent: ReturnType<typeof findComponentForNode>,
) {
  if (!flowPlan) return undefined;
  const flowSteps = flowPlan.steps?.map((step) => ({
    id: step.id,
    title: step.title,
    status: step.status,
    reason: step.reason,
    components: step.components?.map((component) => ({
      id: component.id,
      name: component.name ?? component.componentName,
      componentType: component.componentType,
      purpose: component.purpose,
    })),
  }));
  const currentStep = flowPlan.steps?.find((step) =>
    step.components?.some((component) => {
      const componentName = component.name ?? component.componentName;
      return (
        component.id === matchedComponent?.id ||
        componentName === matchedComponent?.name ||
        componentName === title.value
      );
    }),
  );
  return {
    flowPlanReason: flowPlan.reason,
    shellCategory: flowPlan.shellCategory,
    currentComponent: matchedComponent
      ? {
          id: matchedComponent.id,
          name: matchedComponent.name ?? matchedComponent.componentName,
          componentType: matchedComponent.componentType,
          purpose: matchedComponent.purpose,
        }
      : undefined,
    currentStep: currentStep
      ? {
          id: currentStep.id,
          title: currentStep.title,
          reason: currentStep.reason,
          status: currentStep.status,
        }
      : undefined,
    edges: flowPlan.edges,
    flowSteps,
  };
}

function latestOriginalUserMessage() {
  return sessionManager.latestGlobalPlanningContext?.value.originalUserMessage;
}

const aiNodeContext = computed<AiNodeChatContext | null>(() => {
  if (!stepId.value) {
    return null;
  }
  const flowPlan =
    sessionManager.latestGlobalPlanningContext?.value.flowPlan ??
    sessionManager.latestFlowPlan?.value;
  const matchedComponent = findComponentForNode(flowPlan, stepId.value);
  const flowPlanContext = buildFlowPlanContext(flowPlan, matchedComponent);
  return {
    componentType: stepType.value,
    flowPlanContext,
    flowPlanReason: flowPlan?.reason,
    flowStepPurpose: matchedComponent?.purpose,
    form: formData.value,
    lineageState: sessionManager.lineageStateForNode(stepId.value),
    nodeId: stepId.value,
    originalUserMessage: latestOriginalUserMessage(),
    requiredMissingProperties: sessionManager.requiredMissingPropertiesForNode(stepId.value),
    suggestedForm: matchedComponent?.suggested_form as Record<string, unknown> | null ?? null,
    title: title.value,
  };
});

async function refreshAiConfiguredStatus() {
  try {
    const result = await fetchAiStatusApi();
    aiConfigured.value = result.configured;
  } catch {
    aiConfigured.value = false;
  }
}

function showAiNotConfiguredMessage() {
  ElMessage.warning('管理员尚未配置 AI 模型 API 密钥，节点 AI 暂不可用');
}

watch(
  aiNodeContext,
  (context) => {
    if (!visible.value || !context) return;
    sessionManager.updateNodeConversationContext(context);
  },
  { deep: true },
);

function enableNodeAi() {
  sessionManager.onApplyFormSuggestion.value = (suggestion) => {
    applySuggestionToForm(suggestion);
  };
}

function disableNodeAi() {
  if (sessionManager.onApplyFormSuggestion.value) {
    sessionManager.onApplyFormSuggestion.value = null;
  }
  restoreCanvasConversation();
}

async function activateNodeAiSessionSilently() {
  await refreshAiConfiguredStatus();
  if (!aiConfigured.value) return;
  const context = aiNodeContext.value;
  if (!context) return;
  await sessionManager.startNodeConversation(context);
}

async function toggleNodeAi() {
  aiCollapsed.value = !aiCollapsed.value;
  if (aiCollapsed.value) {
    disableNodeAi();
    return;
  }
  await refreshAiConfiguredStatus();
  if (!aiConfigured.value) {
    showAiNotConfiguredMessage();
    aiCollapsed.value = true;
    return;
  }
  enableNodeAi();
  await nextTick();
}

onBeforeUnmount(() => {
  disableNodeAi();
});

function applySuggestionToForm(suggestion: FormSuggestionItem) {
  setJsonPathValue(formData.value, suggestion.targetPath, cloneValue(suggestion.value));
  formData.value = { ...formData.value };
}

async function syncSavedNodeContext(savedForm: Record<string, any>) {
  const sessionId = sessionManager.activeNodeSession.value?.id;
  if (!sessionId) return;
  try {
    await saveNodeFormContextApi(sessionId, {
      form: cloneValue(savedForm) as Record<string, unknown>,
      message: `用户保存节点表单：${title.value || stepType.value}`,
    });
  } catch (error) {
    console.warn('[ComponentDialog] sync saved node context failed', error);
  }
}

function cloneValue(value: unknown) {
  if (value == null || typeof value !== 'object') {
    return value;
  }
  try {
    return JSON.parse(JSON.stringify(value));
  } catch {
    return value;
  }
}

type JsonPathToken = number | string;

function setJsonPathValue(target: Record<string, any>, path: string, value: unknown) {
  const tokens = parseJsonPath(path);
  if (tokens.length === 0) {
    if (value && typeof value === 'object' && !Array.isArray(value)) {
      Object.assign(target, value);
    }
    return;
  }
  let cursor: any = target;
  for (let index = 0; index < tokens.length - 1; index++) {
    const token = tokens[index];
    const nextToken = tokens[index + 1];
    if (token == null) continue;
    if (cursor[token] == null || typeof cursor[token] !== 'object') {
      cursor[token] = typeof nextToken === 'number' ? [] : {};
    }
    cursor = cursor[token];
  }
  const finalToken = tokens[tokens.length - 1];
  if (finalToken != null) {
    cursor[finalToken] = value;
  }
}

function parseJsonPath(path: string): JsonPathToken[] {
  if (!path || path === '$') {
    return [];
  }
  const normalized = path.startsWith('$.') ? path.slice(2) : path.replace(/^\$\.?/, '');
  const tokens: JsonPathToken[] = [];
  const tokenPattern = /([^[.\]]+)|\[(\d+)\]/g;
  let match: RegExpExecArray | null;
  while ((match = tokenPattern.exec(normalized)) !== null) {
    const key = match[2] == null ? match[1] : Number(match[2]);
    if (key != null) {
      tokens.push(key);
    }
  }
  return tokens;
}

/** 步骤组件的引用 */
const stepComponentRef = shallowRef<any>(null);

/**
 * 检查组件名称是否与画布上其他节点重复
 *
 * @param name - 待检查的名称
 * @param excludeCell - 排除的节点（当前正在编辑的节点）
 */
function isNameDuplicate(name: string, excludeCell: mxCell): boolean {
  const g = graph?.value;
  if (!g) return false;
  const model = g.getModel();
  const root = model.getRoot();
  const childCount = model.getChildCount(root);
  for (let i = 0; i < childCount; i++) {
    const layer = model.getChildAt(root, i);
    const children = model.getChildren(layer);
    if (!children) continue;
    for (const cell of children) {
      if (cell.vertex && cell.id !== excludeCell.id) {
        const cellTitle = cell.getAttribute('title') ?? '';
        if (cellTitle === name) return true;
      }
    }
  }
  return false;
}

/**
 * 打开编辑对话框
 *
 * @param cell - mxGraph mxCell 实例
 * @param preNodes - 上游步骤列表
 * @param nextNodes - 下游步骤列表
 * @param isNew - 是否为新拖入的节点
 */
function open(
  cell: mxCell,
  preNodes: StepNode[] = [],
  nextNodes: StepNode[] = [],
  isNew = false,
) {
  cellRef.value = cell;
  stepId.value = cell.id ?? '';
  fieldsByStep.value = {};
  fieldsLoaded.value = false;
  const content = exportToCompressedXml();

  // mxGraph 中 cell.value 是 XML Element，直接调用 getAttribute
  const cellValue = cell.value ?? cell;
  title.value = cellValue?.getAttribute?.('title') ?? '';

  // mxGraph 中 cell.style 是字符串，如 "TableInputMeta;shape=label;..."
  // 步骤类型就是 style 字符串中第一个分号前的部分
  const styleStr: string = cell.style ?? '';
  stepType.value = styleStr.split(';')[0] ?? '';

  isNewStep.value = isNew;

  // 从 cell 属性恢复表单数据
  const formStr = cellValue?.getAttribute?.('form') as string | undefined;
  try {
    formData.value = formStr ? JSON.parse(formStr) : { name: title.value };
  } catch {
    formData.value = { name: title.value };
  }
  formData.value.name = title.value;

  previousSteps.value = preNodes;
  nextSteps.value = nextNodes;

  aiCollapsed.value = true;
  void refreshAiConfiguredStatus();
  disableNodeAi();
  visible.value = true;
  void activateNodeAiSessionSilently();

  const shellId = props.shellContext?.id;
  const category = props.shellContext?.category;
  if ((category === '1' || category === '2') && shellId && content) {
    const requestSequence = ++fieldRequestSequence;
    fieldsLoading.value = true;
    fetchStepFieldsPreview(category, shellId, content)
      .then((result) => {
        if (requestSequence !== fieldRequestSequence) return;
        fieldsByStep.value = result;
        fieldsLoaded.value = true;
        // 检测上游字段重名冲突,有冲突则弹框提示并软阻断(关闭对话框)
        // 用户必须回上游节点修改字段名后才能继续配置当前节点
        const currentPreview = stepId.value
          ? result[String(stepId.value)]
          : undefined;
        const conflicts = currentPreview?.fieldConflicts ?? [];
        if (conflicts.length > 0) {
          showFieldConflictWarning(conflicts);
        }
      })
      .catch((error) => {
        if (requestSequence !== fieldRequestSequence) return;
        console.warn('[ComponentDialog] Kettle字段预览失败，使用原字段推导', error);
      })
      .finally(() => {
        if (requestSequence === fieldRequestSequence) {
          fieldsLoading.value = false;
        }
      });
  }
}

/**
 * 上游字段重名冲突软阻断:弹框提示冲突字段,确认后关闭对话框。
 * 用户必须回上游节点修改重名字段后才能继续配置当前节点。
 */
function showFieldConflictWarning(conflicts: string[]) {
  const fieldList = conflicts.map((name) => `"${name}"`).join('、');
  ElMessageBox.alert(
    `上游节点输出字段中存在重名: ${fieldList}。请修改上游节点中重名字段的输出名称后,再配置当前节点。`,
    '字段重名冲突',
    {
      confirmButtonText: '知道了',
      type: 'warning',
    },
  ).then(() => {
    handleClose();
  }).catch(() => {
    // 用户点击关闭按钮或 ESC,仍然关闭对话框(软阻断)
    handleClose();
  });
}

/**
 * 保存表单并关闭对话框
 * 调用步骤组件暴露的 submitForm() 方法获取结果
 *
 * 对应旧框架 closePropertiesDialog()：
 * - 将表单数据写回 cell 的 XML value 元素
 * - 通过 graph.getModel().setValue() 通知画布刷新
 */
async function handleSave() {
  const stepComp = stepComponentRef.value;
  if (!stepComp?.submitForm) {
    handleClose();
    return;
  }

  // 通用校验：优先调用组件自定义 validateForm()，否则检查必填的"步骤名称"
  if (typeof stepComp.validateForm === 'function') {
    if (!stepComp.validateForm()) return;
  } else {
    const name = (formData.value?.name ?? '').trim();
    if (!name) {
      ElMessage.warning('请填写步骤名称');
      return;
    }
  }

  let result: StepFormResult;
  try {
    result = await stepComp.submitForm();
  } catch (error) {
    console.error('[ComponentDialog] submitForm error:', error);
    ElMessage.error('表单提交失败，请检查输入');
    return;
  }

  if (result.state) {
    const cell = cellRef.value;
    if (cell) {
      // 名称唯一性校验
      const newName = result.mxCellProperties.name || title.value;
      if (isNameDuplicate(newName, cell)) {
        ElMessage.error(`组件名称 "${newName}" 已存在，请使用其他名称`);
        return;
      }

      const model = graph?.value?.getModel();
      if (model) {
        applyStepFormResultToCell(cell, model, result);
        emit('saved', cell, result.mxCellProperties);
        void syncSavedNodeContext(result.mxCellProperties);
      }
    }
    visible.value = false;
    disableNodeAi();
    emit('close');
  }
}

function restoreCanvasConversation() {
  sessionManager.focusCurrentCanvasConversation();
}

/** 关闭对话框（不保存） */
function handleClose() {
  visible.value = false;
  cellRef.value = null;
  fieldRequestSequence++;
  stepId.value = '';
  fieldsByStep.value = {};
  fieldsLoaded.value = false;
  fieldsLoading.value = false;
  isNewStep.value = false;
  aiCollapsed.value = true;
  disableNodeAi();
  emit('close');
}

defineExpose({ open });
</script>

<template>
  <ElDialog
    v-model="visible"
    :close-on-click-modal="false"
    :close-on-press-escape="true"
    :title="title"
    append-to-body
    class="etl-component-dialog"
    destroy-on-close
    :width="aiCollapsed ? '50%' : '82%'"
    @close="handleClose"
  >
    <div
      class="etl-component-dialog__body"
      :class="{ 'is-ai-collapsed': aiCollapsed }"
    >
      <div class="etl-component-dialog__form">
        <ElForm class="etl-step-form" label-position="top">
          <component
            :is="currentComponent"
            v-if="currentComponent"
            ref="stepComponentRef"
            v-bind="currentComponentProps"
          />
          <div v-else class="flex h-48 items-center justify-center text-gray-400">
            未注册的步骤类型: {{ stepType }}
          </div>
        </ElForm>
      </div>

      <aside class="etl-component-dialog__ai">
        <button
          class="etl-component-dialog__ai-toggle"
          type="button"
          @click="toggleNodeAi"
        >
          <Bot class="size-6" />
          <span v-if="!aiCollapsed">收起 AI</span>
        </button>
        <AiChatPanel
          v-if="!aiCollapsed"
          embedded
          :node-context="aiNodeContext"
          scope="node"
          class="etl-component-dialog__ai-panel"
        />
      </aside>
    </div>

    <template #footer>
      <ElButton @click="handleClose">取消</ElButton>
      <ElButton type="primary" @click="handleSave">保存</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
:deep(.etl-step-form .el-form-item) {
  margin-bottom: 12px;
}

:deep(.etl-step-form .el-form-item__label) {
  line-height: 20px;
  margin-bottom: 4px;
}

:deep(.etl-step-form .el-tabs__header) {
  margin-bottom: 12px;
}

:deep(.etl-component-dialog) {
  display: flex;
  max-height: 80vh;
  flex-direction: column;
  transition: width 0.3s ease;
}

:deep(.etl-component-dialog .el-dialog__body) {
  min-height: 0;
  padding-top: 8px;
  overflow: hidden;
}

:deep(.etl-component-dialog .el-dialog__header),
:deep(.etl-component-dialog .el-dialog__footer) {
  flex-shrink: 0;
}

.etl-component-dialog__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(300px, 40%);
  grid-template-rows: 1fr;
  gap: 16px;
  height: min(640px, calc(80vh - 136px));
  max-height: calc(80vh - 136px);
  min-height: 0;
  overflow: hidden;
  transition: grid-template-columns 0.3s ease;
}

.etl-component-dialog__body.is-ai-collapsed {
  grid-template-columns: minmax(0, 1fr) 36px;
}

.etl-component-dialog__form {
  min-height: 0;
  min-width: 0;
  overflow: auto;
  padding-right: 4px;
}

.etl-component-dialog__ai {
  min-height: 0;
  min-width: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.etl-component-dialog__ai-toggle {
  display: flex;
  gap: 6px;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 36px;
  color: hsl(var(--muted-foreground));
  border-bottom: 1px solid hsl(var(--border));
}

.is-ai-collapsed .etl-component-dialog__ai {
  border: none;
}

.is-ai-collapsed .etl-component-dialog__ai-toggle {
  height: 100%;
  color: hsl(var(--primary));
  border-bottom: none;
  writing-mode: vertical-rl;
}

.etl-component-dialog__ai-panel {
  flex: 1 1 0;
  min-height: 0;
  overflow: hidden;
}
</style>
