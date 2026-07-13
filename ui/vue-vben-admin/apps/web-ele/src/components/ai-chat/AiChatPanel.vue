<script lang="ts" setup>
import type {
  AiHistoryItem,
  AiMessage,
  AiNodeChatContext,
  ClarificationOption,
  ClarificationPayload,
  CreateShellRequestPayload,
  FlowPlanConfigTaskPayload,
  FlowRepairActionPayload,
  FlowPlanPayload,
  FormSuggestionItem,
  NodeFormPatchBundlePayload,
  RequiredMissingPropertyPayload,
  TransparencyLevel,
} from './types';

import { computed, nextTick, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import {
  Bot,
  CornerDownLeft,
  FilePlus2,
  History,
  LoaderCircle,
  Trash2,
} from '@vben/icons';

import {
  ElButton,
  ElInput,
  ElMessage,
  ElSegmented,
  ElTooltip,
} from 'element-plus';

import { type Project, searchProjectsApi } from '#/api/basic';
import {
  fetchShellsByParentApi,
  fetchShellsByProjectApi,
  saveShellApi,
  type Shell,
} from '#/api/shell';

import CodeEditor from '../etl-designer/base/CodeEditor.vue';
import AiChatHistory from './AiChatHistory.vue';
import AiClarificationCard from './AiClarificationCard.vue';
import AiComponentConfigCard from './AiComponentConfigCard.vue';
import AiFlowConfigurationCard from './AiFlowConfigurationCard.vue';
import AiFlowPlanCard from './AiFlowPlanCard.vue';
import AiFlowRepairResultCard from './AiFlowRepairResultCard.vue';
import AiMetadataFieldCard from './AiMetadataFieldCard.vue';
import AiMetadataTableCard from './AiMetadataTableCard.vue';
import {
  formatSqlSuggestionPreview,
  isSqlSuggestion,
  previewSuggestionValue,
} from './suggestion-preview';
import { useAiChat } from './useAiChat';

defineOptions({ name: 'AiChatPanel' });

type DirectoryOption = Shell & { displayName: string };

const props = withDefaults(
  defineProps<{
    aiSuggesting?: boolean;
    aiSuggestionMessage?: string;
    embedded?: boolean;
    nodeContext?: AiNodeChatContext | null;
    scope?: 'global' | 'node';
  }>(),
  {
    aiSuggesting: false,
    aiSuggestionMessage: '',
    embedded: false,
    nodeContext: null,
    scope: 'global',
  },
);

const route = useRoute();
const router = useRouter();
const inputText = ref('');
const showHistory = ref(false);
const messageScroller = ref<HTMLElement>();
const createFlow = ref({
  directoryId: null as null | number,
  directories: [] as DirectoryOption[],
  loadingDirectories: false,
  loadingProjects: false,
  name: '',
  projectId: null as null | number,
  projectsLoaded: false,
  projects: [] as Project[],
});

const {
  activeSession,
  activeOrchestration,
  activateShell,
  attachGlobalDraftToShell,
  applyFlowToCanvas,
  applyCanvasPatchCommand,
  canvasBinding,
  clearActive,
  focusedCanvasSession,
  focusCurrentCanvasConversation,
  history,
  isLoading,
  messages,
  onApplyFormSuggestion,
  refreshHistory,
  runFlowRepair,
  sendClarificationAnswer,
  sendFieldSelection,
  sendMessage,
  sendTableSelection,
  startNodeConversation,
  startNewFlowConversation,
  setTransparencyLevel,
  transparencyLevel,
  updateNodeConversationContext,
} = useAiChat();

const isOnCanvas = computed(() => activeSession.value !== null);
const hasFocusedCanvas = computed(() => focusedCanvasSession.value !== null);
const isNewFlowMode = computed(
  () => hasFocusedCanvas.value && activeSession.value === null,
);
const isNodeScope = computed(() => props.scope === 'node');
const isNodeConversationMode = computed(
  () => isNodeScope.value && Boolean(props.nodeContext) && activeSession.value === null,
);
const showNewConversationButton = computed(() =>
  isNodeScope.value ? messages.value.length > 0 : true,
);
const showClearConversationButton = computed(() =>
  isOnCanvas.value || isNodeConversationMode.value || messages.value.length > 0,
);
const canvasLabel = computed(() =>
  activeSession.value?.shellCategory === 'job' ? '作业' : '转换',
);
const nodeRequiredMissingProperties = computed(
  () => props.nodeContext?.requiredMissingProperties ?? [],
);
const inputPlaceholder = computed(() =>
  isNodeScope.value
    ? '围绕当前节点提问，或描述要修改的节点配置...'
    : isOnCanvas.value
    ? `描述当前${canvasLabel.value}要实现的流程...`
    : '描述你想要的 ETL 流程，或提问 ETL 设计问题...',
);
const routeDatasourceId = computed(() => {
  const id = Number(route.query.datasourceId);
  return Number.isFinite(id) && id > 0 ? id : undefined;
});
const routeProjectId = computed(() => {
  const id = Number(route.query.projectId);
  return Number.isFinite(id) && id > 0
    ? id
    : (activeSession.value?.projectId ??
        focusedCanvasSession.value?.projectId ??
        undefined);
});
const transparencyOptions = [
  { label: '简易模式', value: 'summary' },
  { label: '标准模式', value: 'standard' },
  { label: '专家模式', value: 'detailed' },
];

function fieldDisplayName(field: RequiredMissingPropertyPayload) {
  return field.displayName || field.fieldName || field.formJsonPath || '未命名字段';
}

const stageTextMap: Record<string, string> = {
  ASK_FLOW_CLARIFICATION: '正在整理需要追问的问题...',
  CONFIRM_FIELDS: '正在根据已选表匹配字段...',
  CONFIRM_TABLES: '正在根据已选数据源匹配表...',
  GENERATE_CANVAS: '正在生成画布脚本...',
  MATCH_FIELDS: '正在分析字段用途...',
  MATCH_TABLES: '正在查找候选数据表...',
  PLAN_FLOW: '正在规划 ETL 流程...',
  REFINE_CANVAS: '正在打磨画布配置...',
  RETRIEVE_EXAMPLES: '正在检索组件样例...',
  VALIDATE_OUTPUT: '正在校验生成结果...',
};
const processingText = computed(() => {
  const stage = activeOrchestration.value?.stage;
  if (stage && stageTextMap[stage]) {
    return stageTextMap[stage];
  }
  if (isNodeScope.value) {
    return 'AI 正在分析当前节点...';
  }
  if (isNewFlowMode.value) {
    return 'AI 正在规划新流程...';
  }
  return 'AI 正在分析需求...';
});

onMounted(async () => {
  await refreshHistory();
  if (isNodeScope.value && props.nodeContext) {
    await startNodeConversation(props.nodeContext);
  }
  scrollToBottom();
});

watch(
  () =>
    props.nodeContext
      ? `${props.nodeContext.nodeId ?? ''}:${props.nodeContext.componentType ?? ''}`
      : '',
  async () => {
    if (!isNodeScope.value || !props.nodeContext) return;
    await startNodeConversation(props.nodeContext);
    scrollToBottom();
  },
);

watch(
  () => props.nodeContext,
  (context) => {
    if (!isNodeScope.value) return;
    updateNodeConversationContext(context);
  },
  { deep: true },
);

watch(
  messages,
  async (items) => {
    if (items.some((message) => message.createShellRequest)) {
      await ensureProjectsLoaded();
    }
  },
  { deep: true },
);

function scrollToBottom() {
  nextTick(() => {
    if (messageScroller.value) {
      messageScroller.value.scrollTop = messageScroller.value.scrollHeight;
    }
  });
}

async function submit() {
  const text = inputText.value.trim();
  if (!text || isLoading.value) return;
  inputText.value = '';
  try {
    await sendMessage(text, canvasBinding.value?.version.value ?? 0, {
      datasourceId: routeDatasourceId.value,
      orchestrationContext:
        isNodeScope.value && props.nodeContext
          ? { nodeChatContext: props.nodeContext, nodeScopedConversation: true }
          : undefined,
      projectId: isOnCanvas.value ? routeProjectId.value : undefined,
    });
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || 'AI 请求失败');
    }
  } finally {
    scrollToBottom();
  }
}

async function ensureProjectsLoaded() {
  if (createFlow.value.projectsLoaded || createFlow.value.loadingProjects) {
    return;
  }
  createFlow.value.loadingProjects = true;
  try {
    createFlow.value.projects = (await searchProjectsApi()) ?? [];
    createFlow.value.projectsLoaded = true;
  } catch {
    ElMessage.error('加载工程列表失败');
  } finally {
    createFlow.value.loadingProjects = false;
  }
}

async function reloadProjects() {
  createFlow.value.projectsLoaded = false;
  await ensureProjectsLoaded();
}

async function selectCreateProject(projectId: number) {
  createFlow.value.projectId = projectId;
  createFlow.value.directoryId = null;
  createFlow.value.directories = [];
  createFlow.value.loadingDirectories = true;
  try {
    createFlow.value.directories = await loadDirectoryOptions(projectId);
  } catch {
    ElMessage.error('加载目录列表失败');
  } finally {
    createFlow.value.loadingDirectories = false;
  }
}

async function loadDirectoryOptions(projectId: number) {
  const directories: DirectoryOption[] = [];
  const visited = new Set<number>();

  async function collect(items: Shell[], parentPath: string[]) {
    for (const item of items ?? []) {
      if (item.category !== '0' || !item.id) {
        continue;
      }
      if (visited.has(item.id)) {
        continue;
      }
      visited.add(item.id);
      const currentPath = [...parentPath, item.name || `目录${item.id}`];
      directories.push({
        ...item,
        displayName: currentPath.join('-'),
      });
      const children = await fetchShellsByParentApi(projectId, item.id);
      await collect(children ?? [], currentPath);
    }
  }

  await collect(await fetchShellsByProjectApi(projectId), []);
  return directories;
}

async function selectCreateDirectory(directoryId: number) {
  createFlow.value.directoryId = directoryId;
}

function projectMeta(project: Project) {
  const parts = [
    project.description,
    project.manager ? `负责人：${project.manager}` : '',
  ].filter(Boolean);
  return parts.join(' · ') || '暂无描述';
}

function directoryMeta(directory: Shell) {
  const parts = [
    directory.description,
    directory.createTime ? `创建时间：${directory.createTime}` : '',
  ].filter(Boolean);
  return parts.join(' · ') || '暂无描述';
}

function defaultShellName(payload: CreateShellRequestPayload) {
  return payload.name || 'AI生成脚本';
}

function createCategory(payload: CreateShellRequestPayload) {
  return payload.category || (payload.shellCategory === 'job' ? '1' : '2');
}

async function createShellFromAi(payload: CreateShellRequestPayload) {
  if (!createFlow.value.projectId) {
    ElMessage.warning('请先选择工程');
    return;
  }
  if (!createFlow.value.directoryId) {
    ElMessage.warning('请先选择目录');
    return;
  }
  const name = createFlow.value.name.trim();
  if (!name) {
    ElMessage.warning('请输入脚本名称');
    return;
  }
  try {
    const shell = await saveShellApi({
      category: createCategory(payload),
      name,
      parentId: createFlow.value.directoryId,
      projectId: createFlow.value.projectId,
    });
    if (!shell.id) {
      throw new Error('脚本创建失败');
    }
    await router.push({
      name: 'EtlCanvas',
      query: {
        category: createCategory(payload),
        id: String(shell.id),
        name: shell.name || name,
        parentId: String(createFlow.value.directoryId),
        projectId: String(createFlow.value.projectId),
      },
    });
    await activateShell(shell.id);
    attachGlobalDraftToShell(shell.id);
    focusCurrentCanvasConversation();
    ElMessage.success('已创建空画布，请按待配置节点继续完善流程');
  } catch (error: any) {
    ElMessage.error(error?.message || '创建画布失败');
  }
}

function goProjectManagement() {
  router.push({ name: 'BasicProject' });
}

function goOnlineDesign(projectId?: number) {
  router.push({
    name: 'EtlDesign',
    query: projectId ? { projectId: String(projectId) } : undefined,
  });
}

async function selectClarification(
  payload: ClarificationPayload,
  option: ClarificationOption,
) {
  if (isLoading.value) return;
  try {
    await sendClarificationAnswer(payload, option, {
      datasourceId: routeDatasourceId.value,
      shellVersion: canvasBinding.value?.version.value ?? 0,
    });
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || 'AI 请求失败');
    }
  } finally {
    scrollToBottom();
  }
}

function latestFlowPlan(): FlowPlanPayload | undefined {
  for (let index = messages.value.length - 1; index >= 0; index--) {
    const flowPlan = messages.value[index]?.flowPlan;
    if (flowPlan) return flowPlan;
  }
  return undefined;
}

function latestUserMessage(): string | undefined {
  for (let index = messages.value.length - 1; index >= 0; index--) {
    const message = messages.value[index];
    if (
      message?.role === 'user' &&
      message.content?.trim() &&
      !isProcessMessage(message.content)
    ) {
      return message.content;
    }
  }
  return undefined;
}

function isProcessMessage(content: string) {
  return [
    '应用到流程',
    '已补充组件配置',
    '已选择数据表',
    '已选择字段',
  ].includes(content.trim());
}

function latestPlanningContext() {
  const flowPlan = latestFlowPlan();
  const originalUserMessage = latestUserMessage();
  return {
    ...(flowPlan ? { flowPlan } : {}),
    ...(originalUserMessage ? { originalUserMessage } : {}),
  };
}

async function submitTableSelection(tableMetadataIds: number[]) {
  if (isLoading.value) return;
  try {
    await sendTableSelection(tableMetadataIds, {
      datasourceId: routeDatasourceId.value,
      orchestrationContext: latestPlanningContext(),
      shellVersion: canvasBinding.value?.version.value ?? 0,
    });
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || 'AI 请求失败');
    }
  } finally {
    scrollToBottom();
  }
}

async function submitComponentConfig(
  answers: Record<string, Record<string, unknown>>,
) {
  if (isLoading.value) return;
  try {
    await applyFlowToCanvas(answers, {
      datasourceId: routeDatasourceId.value,
      orchestrationContext: latestPlanningContext(),
      shellVersion: canvasBinding.value?.version.value ?? 0,
    });
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || 'AI 请求失败');
    }
  } finally {
    scrollToBottom();
  }
}

async function submitFieldSelection(fieldMetadataIds: number[]) {
  if (isLoading.value) return;
  try {
    await sendFieldSelection(fieldMetadataIds, {
      datasourceId: routeDatasourceId.value,
      orchestrationContext: latestPlanningContext(),
      shellVersion: canvasBinding.value?.version.value ?? 0,
    });
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || 'AI 请求失败');
    }
  } finally {
    scrollToBottom();
  }
}

async function resolveResourceAmbiguity(
  action: FlowRepairActionPayload,
  resourceKey: string,
  value: unknown,
) {
  if (isLoading.value) return;
  try {
    await runFlowRepair(
      [
        {
          ...action,
          payload: {
            ...(action.payload ?? {}),
            selectedRuntimeFacts: {
              [resourceKey]: value,
            },
          },
        },
      ],
      {
        datasourceId: routeDatasourceId.value,
        orchestrationContext: latestPlanningContext(),
        shellVersion: canvasBinding.value?.version.value ?? 0,
      },
    );
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || '执行流程修复失败');
    }
  } finally {
    scrollToBottom();
  }
}

async function confirmNodeFormPatch(bundle: NodeFormPatchBundlePayload) {
  if (isLoading.value || !bundle.suggestions?.length) return;
  try {
    await runFlowRepair(
      [
        {
          actionType: 'confirm_node_form_patch',
          componentType: bundle.componentType,
          nodeId: bundle.nodeId,
          payload: {
            acceptedSuggestions: bundle.suggestions,
            ...(bundle.metadata ?? {}),
          },
          reason: bundle.explanation,
        },
      ],
      {
        datasourceId: routeDatasourceId.value,
        orchestrationContext: latestPlanningContext(),
        shellVersion: canvasBinding.value?.version.value ?? 0,
      },
    );
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || '确认表单建议失败');
    }
  } finally {
    scrollToBottom();
  }
}

function openNodeForm(nodeId: string) {
  if (!nodeId) return;
  window.dispatchEvent(
    new CustomEvent('ai-chat:open-node-form', {
      detail: { nodeId },
    }),
  );
}

async function applyNodeFormPatch(task: FlowPlanConfigTaskPayload) {
  const confirmedPatch = task.confirmedNodeFormPatch;
  const suggestions = Array.isArray(confirmedPatch?.suggestions)
    ? confirmedPatch.suggestions
    : [];
  if (!suggestions.length) return;
  if (!onApplyFormSuggestion.value) {
    ElMessage.warning('请先打开对应节点表单，再应用已确认建议');
    return;
  }
  const appliedSuggestions: FormSuggestionItem[] = suggestions.map((suggestion) => ({
    ...suggestion,
    explanation: suggestion.explanation ?? '',
  }));
  try {
    for (const suggestion of appliedSuggestions) {
      onApplyFormSuggestion.value(suggestion);
    }
    await runFlowRepair(
      [
        {
          actionType: 'apply_confirmed_node_form_patch',
          componentType: task.componentType,
          nodeId: task.nodeId,
          payload: {
            applied: true,
            appliedSuggestions,
            confirmedNodeFormPatch: confirmedPatch,
          },
        },
      ],
      {
        datasourceId: routeDatasourceId.value,
        orchestrationContext: latestPlanningContext(),
        shellVersion: canvasBinding.value?.version.value ?? 0,
      },
    );
    ElMessage.success('已应用并回写表单建议状态');
  } catch (error: any) {
    if (error?.name !== 'AbortError') {
      ElMessage.error(error?.message || '应用表单建议失败');
    }
  } finally {
    scrollToBottom();
  }
}

function updateTransparencyLevel(value: boolean | number | string) {
  setTransparencyLevel(value as TransparencyLevel);
}

function applyFormSuggestion(suggestion: FormSuggestionItem) {
  if (!onApplyFormSuggestion.value) {
    ElMessage.warning('当前表单暂不支持自动应用该建议');
    return;
  }
  onApplyFormSuggestion.value(suggestion);
  ElMessage.success('已应用到当前节点表单');
}

async function applyCanvasPatch(message: AiMessage) {
  if (!message.canvasPatch) return;
  try {
    await applyCanvasPatchCommand(message.canvasPatch);
    message.status = 'applied';
    ElMessage.success('已应用到画布');
  } catch (error: any) {
    ElMessage.error(error?.message || '应用画布补丁失败');
  }
}

function startNewFlow() {
  resetCreateFlow();
  if (isNodeScope.value && props.nodeContext) {
    void startNodeConversation(props.nodeContext);
  } else {
    startNewFlowConversation();
  }
  showHistory.value = false;
  scrollToBottom();
}

function resetCreateFlow() {
  createFlow.value.directoryId = null;
  createFlow.value.directories = [];
  createFlow.value.loadingDirectories = false;
  createFlow.value.name = '';
  createFlow.value.projectId = null;
}

async function openShell(item: AiHistoryItem) {
  if (item.accessStatus !== 'available') return;
  await router.push({
    name: 'EtlCanvas',
    query: {
      category: item.shellCategory === 'job' ? '1' : '2',
      id: String(item.shellId),
      name: item.shellName,
      parentId: '',
      projectId: String(item.projectId),
    },
  });
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault();
    void submit();
  }
}
</script>

<template>
  <div class="ai-chat-panel flex h-full min-h-0 flex-col overflow-hidden" @click.stop>
    <div class="border-border flex items-center justify-between border-b px-4 py-3">
      <div class="flex min-w-0 items-center gap-2">
        <Bot class="text-primary size-5 shrink-0" />
        <span class="font-semibold">设计助手</span>
        <span
          v-if="isOnCanvas"
          class="bg-primary/10 text-primary truncate rounded-full px-2 py-0.5 text-xs"
        >
          {{ activeSession?.title }} · {{ canvasLabel }}
        </span>
        <span
          v-else-if="isNodeConversationMode"
          class="bg-primary/10 text-primary truncate rounded-full px-2 py-0.5 text-xs"
        >
          {{ props.nodeContext?.title || '当前节点' }}
        </span>
        <span
          v-else-if="isNewFlowMode"
          class="bg-amber-500/10 text-amber-600 truncate rounded-full px-2 py-0.5 text-xs"
        >
          新流程
        </span>
      </div>
      <div class="flex items-center gap-1">
        <ElTooltip content="参与历史" placement="bottom">
          <button
            class="text-muted-foreground hover:text-foreground flex size-7 items-center justify-center rounded-md transition-colors"
            type="button"
            @click="showHistory = !showHistory"
          >
            <History :size="16" />
          </button>
        </ElTooltip>
        <ElTooltip
          v-if="showNewConversationButton && !embedded"
          :content="isNodeScope ? '当前节点重新对话' : '新开流程会话'"
          placement="bottom"
        >
          <button
            class="text-muted-foreground hover:text-foreground flex size-7 items-center justify-center rounded-md transition-colors"
            type="button"
            @click="startNewFlow"
          >
            <FilePlus2 :size="16" />
          </button>
        </ElTooltip>
        <ElTooltip
          v-if="showClearConversationButton"
          :content="isNodeScope ? '清空当前节点对话' : '清空对话'"
          placement="bottom"
        >
          <button
            class="text-muted-foreground hover:text-foreground flex size-7 items-center justify-center rounded-md transition-colors"
            data-test="clear-active-chat"
            type="button"
            @click="clearActive"
          >
            <Trash2 :size="16" />
          </button>
        </ElTooltip>
      </div>
    </div>

    <AiChatHistory
      v-if="showHistory"
      :items="history"
      class="border-border border-b"
      @open="openShell"
    />

    <div ref="messageScroller" class="ai-chat-scroller min-h-0 flex-1 overflow-y-auto overflow-x-hidden">
      <div class="ai-chat-messages flex min-h-full flex-col gap-3 p-4">
        <div
          v-if="isNodeScope && nodeRequiredMissingProperties.length > 0"
          class="border-amber-500/30 bg-amber-500/5 text-amber-700 dark:text-amber-300 max-w-[85%] rounded-lg border p-3 text-xs"
        >
          <div class="font-medium">待配置项</div>
          <div class="mt-2 flex flex-wrap gap-1.5">
            <span
              v-for="field in nodeRequiredMissingProperties"
              :key="field.formJsonPath || field.fieldName || field.displayName"
              class="border-amber-500/30 bg-background/70 rounded px-1.5 py-0.5"
            >
              {{ fieldDisplayName(field) }}
            </span>
          </div>
        </div>
        <div
          v-if="messages.length === 0"
          class="text-muted-foreground py-12 text-center text-sm"
        >
          描述你想实现的 ETL 数据流程，我来帮你设计并生成画布。
        </div>
        <div
          v-for="message in messages"
          :key="`${message.id}-${message.requestId}`"
          :class="{ 'items-end': message.role === 'user' }"
          class="flex flex-col"
        >
          <div
            v-if="message.content"
            :class="
              message.role === 'user'
                ? 'bg-primary text-primary-foreground'
                : 'bg-muted'
            "
            class="max-w-[85%] whitespace-pre-wrap rounded-2xl px-4 py-2.5 text-sm"
          >
            {{ message.content }}
          </div>
          <AiClarificationCard
            v-if="message.clarification"
            :disabled="isLoading"
            :payload="message.clarification"
            class="mt-1"
            @select="selectClarification(message.clarification, $event)"
          />
          <AiFlowPlanCard
            v-if="message.flowPlan"
            :payload="message.flowPlan"
            class="mt-1"
          />
          <AiFlowConfigurationCard
            v-if="message.flowConfiguration"
            :disabled="isLoading"
            :payload="message.flowConfiguration"
            class="mt-1"
            @resolve-resource="resolveResourceAmbiguity"
          />
          <AiFlowRepairResultCard
            v-if="message.flowRepairResult"
            :disabled="isLoading"
            :payload="message.flowRepairResult"
            class="mt-1"
            @apply-node-form-patch="applyNodeFormPatch"
            @confirm-node-form-patch="confirmNodeFormPatch"
            @open-node-form="openNodeForm"
          />
          <AiComponentConfigCard
            v-if="message.componentConfigRequirements"
            :disabled="isLoading"
            :payload="message.componentConfigRequirements"
            :project-id="routeProjectId"
            class="mt-1"
            @submit="submitComponentConfig"
          />
          <div
            v-if="message.createShellRequest"
            class="border-border mt-1 max-w-[85%] rounded-lg border p-3"
          >
            <div class="text-sm font-medium">创建流程脚本</div>
            <div
              v-if="message.createShellRequest.reason"
              class="text-muted-foreground mt-1 text-xs"
            >
              {{ message.createShellRequest.reason }}
            </div>
            <div class="mt-3 space-y-2">
              <div>
                <div class="mb-1 flex items-center justify-between gap-2">
                  <span class="text-muted-foreground text-xs">1. 选择工程</span>
                  <ElButton
                    :loading="createFlow.loadingProjects"
                    link
                    size="small"
                    type="primary"
                    @click="reloadProjects"
                  >
                    刷新
                  </ElButton>
                </div>
                <div
                  v-if="createFlow.projects.length > 0"
                  class="ai-create-list"
                >
                  <button
                    v-for="project in createFlow.projects"
                    :key="project.id"
                    :class="{
                      'is-selected': createFlow.projectId === project.id,
                    }"
                    :disabled="isLoading || !project.id"
                    class="ai-create-card"
                    type="button"
                    @click.stop="project.id && selectCreateProject(project.id)"
                  >
                    <span class="ai-create-card-title">
                      {{ project.name || `工程${project.id}` }}
                    </span>
                    <span class="ai-create-card-meta">
                      {{ projectMeta(project) }}
                    </span>
                  </button>
                </div>
                <div
                  v-if="
                    !createFlow.loadingProjects &&
                    createFlow.projects.length === 0
                  "
                  class="text-muted-foreground mt-1 text-xs"
                >
                  还没有工程，请先到工程管理创建工程。
                  <ElButton
                    link
                    size="small"
                    type="primary"
                    @click="goProjectManagement"
                  >
                    去工程管理
                  </ElButton>
                </div>
              </div>

              <div v-if="createFlow.projectId">
                <div class="mb-1 flex items-center justify-between gap-2">
                  <span class="text-muted-foreground text-xs">2. 选择目录</span>
                  <ElButton
                    :loading="createFlow.loadingDirectories"
                    link
                    size="small"
                    type="primary"
                    @click="selectCreateProject(createFlow.projectId)"
                  >
                    刷新
                  </ElButton>
                </div>
                <div
                  v-if="createFlow.directories.length > 0"
                  class="ai-create-list"
                >
                  <button
                    v-for="directory in createFlow.directories"
                    :key="directory.id"
                    :class="{
                      'is-selected': createFlow.directoryId === directory.id,
                    }"
                    :disabled="isLoading || !directory.id"
                    class="ai-create-card"
                    type="button"
                    @click.stop="
                      directory.id && selectCreateDirectory(directory.id)
                    "
                  >
                    <span class="ai-create-card-title">
                      {{ directory.displayName }}
                    </span>
                    <span class="ai-create-card-meta">
                      {{ directoryMeta(directory) }}
                    </span>
                  </button>
                </div>
                <div
                  v-if="
                    !createFlow.loadingDirectories &&
                    createFlow.directories.length === 0
                  "
                  class="text-muted-foreground mt-1 text-xs"
                >
                  当前工程下还没有目录，请先到在线设计中创建目录。
                  <ElButton
                    link
                    size="small"
                    type="primary"
                    @click="goOnlineDesign(createFlow.projectId || undefined)"
                  >
                    去在线设计
                  </ElButton>
                </div>
              </div>

              <div v-if="createFlow.directoryId">
                <div class="text-muted-foreground mb-1 text-xs">
                  3. 输入脚本名称
                </div>
                <ElInput
                  v-model="createFlow.name"
                  :disabled="isLoading"
                  :placeholder="defaultShellName(message.createShellRequest)"
                  clearable
                  size="small"
                  @keyup.enter="createShellFromAi(message.createShellRequest)"
                />
              </div>
            </div>

            <ElButton
              :disabled="
                isLoading ||
                !createFlow.projectId ||
                !createFlow.directoryId ||
                !createFlow.name.trim()
              "
              class="mt-3"
              size="small"
              type="primary"
              @click="createShellFromAi(message.createShellRequest)"
            >
              创建并打开脚本
            </ElButton>
          </div>

          <AiMetadataTableCard
            v-if="message.metadataTableSelection"
            :disabled="isLoading"
            :payload="message.metadataTableSelection"
            class="mt-1"
            @submit="submitTableSelection"
          />
          <AiMetadataFieldCard
            v-if="message.metadataFieldSelection"
            :disabled="isLoading"
            :payload="message.metadataFieldSelection"
            class="mt-1"
            @submit="submitFieldSelection"
          />
          <div
            v-if="message.canvasPatch"
            class="border-primary/30 bg-primary/5 mt-1 max-w-[85%] rounded-lg border p-3"
          >
            <div class="flex items-start justify-between gap-3">
              <div class="min-w-0">
                <div class="text-sm font-medium">AI 画布修改建议</div>
                <div
                  v-if="message.canvasPatch.reason"
                  class="text-muted-foreground mt-1 whitespace-pre-wrap text-xs"
                >
                  {{ message.canvasPatch.reason }}
                </div>
                <div class="text-muted-foreground mt-1 text-xs">
                  共 {{ message.canvasPatch.patches?.length ?? 0 }} 项修改
                </div>
              </div>
              <ElButton
                :disabled="isLoading || message.status === 'applied'"
                size="small"
                type="primary"
                @click="applyCanvasPatch(message)"
              >
                {{ message.status === 'applied' ? '已应用' : '应用到画布' }}
              </ElButton>
            </div>
          </div>
          <div
            v-if="message.formSuggestion"
            class="border-primary/30 bg-primary/5 mt-1 max-w-[85%] rounded-lg border p-3"
          >
            <div class="flex items-center justify-between gap-2">
              <div class="text-sm font-medium">AI 表单配置建议</div>
              <span
                class="rounded px-1.5 py-0.5 text-xs"
                :class="
                  message.formSuggestion.confidence >= 0.7
                    ? 'bg-green-500/10 text-green-600'
                    : 'bg-amber-500/10 text-amber-600'
                "
              >
                置信度 {{ Math.round(message.formSuggestion.confidence * 100) }}%
              </span>
            </div>
            <div
              v-if="message.formSuggestion.explanation"
              class="text-muted-foreground mt-1 whitespace-pre-wrap text-xs"
            >
              {{ message.formSuggestion.explanation }}
            </div>
            <div
              v-if="message.formSuggestion.suggestions?.length"
              class="mt-3 space-y-2"
            >
              <div
                v-for="suggestion in message.formSuggestion.suggestions"
                :key="`${suggestion.targetPath}-${suggestion.title}`"
                class="border-border bg-background rounded-md border p-2.5"
              >
                <div class="flex items-start justify-between gap-2">
                  <div class="min-w-0">
                    <div class="truncate text-sm font-medium">
                      {{ suggestion.title }}
                    </div>
                    <div
                      v-if="suggestion.explanation"
                      class="text-muted-foreground mt-1 text-xs"
                    >
                      {{ suggestion.explanation }}
                    </div>
                  </div>
                  <ElButton
                    :disabled="isLoading"
                    size="small"
                    type="primary"
                    @click="applyFormSuggestion(suggestion)"
                  >
                    应用
                  </ElButton>
                </div>
                <CodeEditor
                  v-if="isSqlSuggestion(suggestion)"
                  :model-value="formatSqlSuggestionPreview(suggestion.value)"
                  class="mt-2 h-[180px] min-h-[120px] w-full"
                  disabled
                  language="sql"
                  max-height="180px"
                  min-height="120px"
                />
                <pre
                  v-else
                  class="bg-muted/70 mt-1 max-h-40 overflow-auto rounded p-2 text-xs leading-5"
                >{{ previewSuggestionValue(suggestion.value) }}</pre>
              </div>
            </div>
            <div
              v-if="message.formSuggestion.hasMetadata"
              class="text-muted-foreground mt-1 text-xs"
            >
              已基于元数据生成配置
            </div>
          </div>
          <span
            v-if="message.status === 'interrupted'"
            class="text-muted-foreground mt-1 text-xs"
          >
            回复已因切换画布而中断
          </span>
        </div>
        <div
          v-if="isLoading"
          class="text-muted-foreground bg-muted/60 flex max-w-[85%] items-center gap-2 rounded-2xl px-4 py-2.5 text-sm"
        >
          <LoaderCircle class="size-4 animate-spin" />
          <span>{{ processingText }}</span>
        </div>
        <div
          v-if="aiSuggesting"
          class="text-muted-foreground bg-primary/5 flex max-w-[85%] items-center gap-2 rounded-2xl px-4 py-2.5 text-sm"
        >
          <LoaderCircle class="text-primary size-4 animate-spin" />
          <span>AI 正在生成表单配置...</span>
        </div>
        <div
          v-if="aiSuggestionMessage && !aiSuggesting"
          class="border-primary/30 bg-primary/5 max-w-[85%] rounded-2xl border px-4 py-2.5 text-sm"
        >
          <div class="mb-1 flex items-center gap-1.5">
            <Bot class="text-primary size-3.5" />
            <span class="text-xs font-medium">AI 配置建议</span>
          </div>
          <div class="text-muted-foreground whitespace-pre-wrap text-xs">
            {{ aiSuggestionMessage }}
          </div>
        </div>

      </div>
    </div>

    <div class="border-border border-t px-4 py-3">
      <div class="mb-2 flex items-center justify-between gap-2">
        <span class="text-muted-foreground text-xs">AI模式</span>
        <ElSegmented
          :model-value="transparencyLevel"
          :options="transparencyOptions"
          data-test="ai-transparency-mode"
          size="small"
          @update:model-value="updateTransparencyLevel"
        />
      </div>
      <div class="bg-muted flex items-end gap-2 rounded-xl px-3 py-2">
        <textarea
          v-model="inputText"
          :placeholder="inputPlaceholder"
          :rows="1"
          class="flex-1 resize-none bg-transparent text-sm outline-none"
          @keydown="handleKeydown"
        ></textarea>
        <button :disabled="!inputText.trim() || isLoading" @click="submit()">
          <LoaderCircle v-if="isLoading" class="size-4 animate-spin" />
          <CornerDownLeft v-else class="size-4" />
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
textarea {
  field-sizing: content;
  min-height: 20px;
  max-height: 100px;
}

.ai-chat-panel {
  min-height: 0;
  overflow: hidden;
}

.ai-chat-scroller {
  flex: 1 1 0;
  min-height: 0;
  overflow-x: hidden;
  overflow-y: auto;
  scrollbar-gutter: stable;
  overscroll-behavior: contain;
}

.ai-create-list {
  display: flex;
  max-height: 180px;
  flex-direction: column;
  gap: 6px;
  overflow-y: auto;
}

.ai-create-card {
  width: 100%;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
  padding: 8px 10px;
  text-align: left;
  transition:
    border-color 0.15s ease,
    background 0.15s ease;
}

.ai-create-card:hover:not(:disabled) {
  border-color: hsl(var(--primary) / 0.55);
  background: hsl(var(--muted) / 0.55);
}

.ai-create-card.is-selected {
  border-color: hsl(var(--primary));
  background: hsl(var(--primary) / 0.08);
}

.ai-create-card:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.ai-create-card-title,
.ai-create-card-meta {
  display: block;
  overflow: hidden;
}

.ai-create-card-title {
  color: hsl(var(--foreground));
  font-size: 13px;
  font-weight: 500;
  overflow-wrap: anywhere;
  white-space: normal;
}

.ai-create-card-meta {
  margin-top: 2px;
  color: hsl(var(--muted-foreground));
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
