import type { Ref } from 'vue';

import { computed, ref, shallowRef, watch } from 'vue';

import type {
  AiChatRequest,
  AiEtlStage,
  AiGlobalPlanningContext,
  AiHistoryItem,
  AiInteractionPayload,
  AiOrchestrationProgress,
  AiMessage,
  AiNodeChatContext,
  AiSession,
  AiSseEvent,
  CanvasPatchCommand,
  CanvasXmlCommand,
  ClarificationAnswer,
  ClarificationOption,
  ClarificationPayload,
  ComponentConfigRequirementsPayload,
  FlowConfigurationPayload,
  FlowPlanConfigTaskPayload,
  FlowRepairActionPayload,
  FlowPlanPayload,
  FlowPlanWarning,
  FlowRepairPlanPayload,
  FlowRepairResultPayload,
  FormSuggestionItem,
  FormSuggestionPayload,
  MetadataFieldSelectionPayload,
  MetadataTableSelectionPayload,
  RequiredMissingPropertyPayload,
  TransparencyLevel,
  ValidationSummaryPayload,
} from './types';

export interface AiSessionManagerApi {
  clear(sessionId: number): Promise<AiSession>;
  getHistory(): Promise<AiHistoryItem[]>;
  getMessages(sessionId: number): Promise<AiMessage[]>;
  getOrCreate(shellId: number): Promise<AiSession>;
  getOrCreateNode?(
    shellId: number,
    context: AiNodeChatContext,
  ): Promise<AiSession>;
  interrupt(
    sessionId: number,
    data: { partialContent?: string; requestId: string },
  ): Promise<unknown>;
  markApplied?(sessionId: number, messageId: number): Promise<unknown>;
  saveCanvas?(data: {
    content: string;
    id: number;
    version: number;
  }): Promise<{ version?: number }>;
  stream?(
    request: AiChatRequest,
    signal: AbortSignal,
    onEvent: (event: AiSseEvent) => void,
  ): Promise<void>;
}

export interface CanvasBinding {
  applyPatch?(patch: CanvasPatchCommand): void;
  applyXml(xml: string): void;
  applyWarnings?(warnings: FlowPlanWarning[]): void;
  exportCompressedXml(): string;
  instanceId: symbol;
  isReady?: Ref<boolean>;
  shellId: number;
  version: Ref<number>;
}

interface SessionState {
  abortController?: AbortController;
  draft: string;
  loading: boolean;
  messages: AiMessage[];
  orchestration?: AiOrchestrationProgress;
  requestId?: string;
  session: AiSession;
}

export interface RequestToken {
  activation: number;
  detached?: boolean;
  requestId: string;
  shellId: number | null;
}

export interface SendMessageOptions {
  autoApplyCanvas?: boolean;
  clarificationAnswer?: ClarificationAnswer;
  datasourceId?: number;
  orchestrationContext?: Record<string, unknown>;
  orchestrationStage?: AiEtlStage;
  projectId?: number;
  repairActions?: FlowRepairActionPayload[];
  repairPlan?: FlowRepairPlanPayload;
  shellVersion?: number;
  systemAction?: boolean;
}

export function assertCanvasTarget(target: {
  activeShellId: null | number;
  bindingShellId?: number;
  commandShellId: number;
  sessionShellId?: number;
}) {
  const values = [
    target.activeShellId,
    target.bindingShellId,
    target.commandShellId,
    target.sessionShellId,
  ];
  if (values.some((value) => value == null) || new Set(values).size !== 1) {
    throw new Error('AI 指令目标与当前画布不一致');
  }
}

export function createAiSessionManager(api: AiSessionManagerApi) {
  const sessions = new Map<number, SessionState>();
  const activeShellId = ref<null | number>(null);
  const canvasBinding = shallowRef<CanvasBinding | null>(null);
  const history = ref<AiHistoryItem[]>([]);
  const pendingCanvasCommand = ref<CanvasXmlCommand | null>(null);
  const pendingCanvasPatchCommand = ref<CanvasPatchCommand | null>(null);
  const pendingFlowPlanWarnings = ref<FlowPlanWarning[]>([]);
  const transparencyLevel = ref<TransparencyLevel>('standard');
  const globalMessages = ref<AiMessage[]>([]);
  const globalDraft = ref('');
  const globalLoading = ref(false);
  const nodeMessages = ref<AiMessage[]>([]);
  const nodeDraft = ref('');
  const nodeLoading = ref(false);
  const nodeContext = ref<AiNodeChatContext | null>(null);
  const nodeState = ref<SessionState | null>(null);
  let globalAbortController: AbortController | undefined;
  let globalRequestId: string | undefined;
  let nodeAbortController: AbortController | undefined;
  let nodeRequestId: string | undefined;
  const newFlowMode = ref(false);
  const revision = ref(0);
  const latestFlowPlan = ref<FlowPlanPayload | null>(null);
  const latestConfigTasks = ref<FlowPlanConfigTaskPayload[]>([]);
  const latestGlobalPlanningContext = ref<AiGlobalPlanningContext>({});
  const onFormSuggestion = ref<((payload: FormSuggestionPayload) => void) | null>(null);
  const onApplyFormSuggestion = ref<((suggestion: FormSuggestionItem) => void) | null>(null);
  const autoApplyCanvasRequestIds = new Set<string>();
  let stopCanvasReadyWatch: (() => void) | null = null;
  let activationSequence = 0;

  const activeState = computed(() => {
    revision.value;
    if (newFlowMode.value || nodeContext.value) {
      return undefined;
    }
    return activeShellId.value == null
      ? undefined
      : sessions.get(activeShellId.value);
  });
  const activeSession = computed(() => activeState.value?.session ?? null);
  const focusedCanvasSession = computed(() =>
    activeShellId.value == null || newFlowMode.value
      ? null
      : (sessions.get(activeShellId.value)?.session ?? null),
  );
  const activeNodeSession = computed(() => nodeState.value?.session ?? null);
  const messages = computed(() => {
    revision.value;
    if (nodeContext.value) {
      return nodeState.value?.messages ?? nodeMessages.value;
    }
    return activeState.value?.messages ?? globalMessages.value;
  });
  const draft = computed(() => {
    revision.value;
    if (nodeContext.value) {
      return nodeState.value?.draft ?? nodeDraft.value;
    }
    return activeState.value?.draft ?? globalDraft.value;
  });
  const isLoading = computed(() => {
    revision.value;
    if (nodeContext.value) {
      return nodeState.value?.loading ?? nodeLoading.value;
    }
    return activeState.value?.loading ?? globalLoading.value;
  });
  const activeOrchestration = computed(() => {
    revision.value;
    return activeState.value?.orchestration ?? null;
  });

  function isProcessMessageContent(content: string) {
    return ['应用到流程', '已补充组件配置', '已选择数据表', '已选择字段'].includes(
      content.trim(),
    );
  }

  function rememberOriginalUserMessage(content: string, systemAction?: boolean) {
    if (systemAction || !content.trim() || isProcessMessageContent(content)) return;
    latestGlobalPlanningContext.value = {
      ...latestGlobalPlanningContext.value,
      originalUserMessage: content,
    };
  }

  function rememberFlowPlan(flowPlan: FlowPlanPayload) {
    latestFlowPlan.value = flowPlan;
    latestGlobalPlanningContext.value = {
      ...latestGlobalPlanningContext.value,
      flowPlan,
    };
  }

  function rememberConfigTasks(tasks: FlowPlanConfigTaskPayload[] | undefined) {
    if (Array.isArray(tasks)) {
      latestConfigTasks.value = tasks;
    }
  }

  function rememberRepairResult(result: FlowRepairResultPayload | undefined) {
    if (Array.isArray(result?.updatedTasks)) {
      latestConfigTasks.value = result.updatedTasks;
    }
  }

  function requiredMissingPropertiesForNode(
    nodeId: number | string,
  ): RequiredMissingPropertyPayload[] {
    const task = latestConfigTasks.value.find(
      (item) => String(item.nodeId) === String(nodeId),
    );
    const requiredMissingProperties = task?.metadataState?.requiredMissingProperties;
    return Array.isArray(requiredMissingProperties)
      ? requiredMissingProperties.filter(
          (item): item is RequiredMissingPropertyPayload =>
            item !== null && typeof item === 'object',
        )
      : [];
  }

  function lineageStateForNode(nodeId: number | string): Record<string, unknown> | undefined {
    const task = latestConfigTasks.value.find(
      (item) => String(item.nodeId) === String(nodeId),
    );
    const lineageState = task?.lineageState;
    return lineageState && typeof lineageState === 'object' ? lineageState : undefined;
  }

  function refreshGlobalPlanningContext() {
    const stateMessages = activeState.value?.messages ?? globalMessages.value;
    const flowPlan = [...stateMessages].reverse().find((message) => message.flowPlan)?.flowPlan;
    const originalUserMessage = [...stateMessages].reverse().find((message) => {
      if (message.role !== 'user' || !message.content?.trim()) return false;
      return !isProcessMessageContent(message.content);
    })?.content;
    latestGlobalPlanningContext.value = {
      ...latestGlobalPlanningContext.value,
      ...(flowPlan ? { flowPlan } : {}),
      ...(originalUserMessage ? { originalUserMessage } : {}),
    };
  }

  async function activateShell(
    shellId: number,
    options: { forceReload?: boolean } = {},
  ) {
    if (
      !options.forceReload &&
      activeShellId.value === shellId &&
      sessions.has(shellId)
    ) {
      return;
    }
    void interruptActive().catch(() => {
      // 中断落库失败不能阻止路由切换；旧请求已在本地失效。
    });
    const activation = ++activationSequence;
    activeShellId.value = shellId;
    pendingCanvasCommand.value = null;
    pendingCanvasPatchCommand.value = null;
    revision.value++;

    const session = await api.getOrCreate(shellId);
    const loadedMessages = (await api.getMessages(session.id)).map(
      normalizeMessage,
    );
    if (
      activation !== activationSequence ||
      activeShellId.value !== shellId
    ) {
      return;
    }
    const mergedMessages = mergeLoadedMessages(
      loadedMessages,
      sessions.get(shellId)?.messages,
    );
    sessions.set(shellId, {
      draft: '',
      loading: false,
      messages: mergedMessages,
      session,
    });
    newFlowMode.value = false;
    pendingCanvasCommand.value = null;
    const pendingPatchMessage = [...mergedMessages].reverse().find(
      (message) =>
        message.role === 'assistant' &&
        message.status === 'completed' &&
        Boolean(message.canvasPatch),
    );
    pendingCanvasPatchCommand.value = pendingPatchMessage?.canvasPatch ?? null;
    revision.value++;
  }

  function mergeLoadedMessages(
    loadedMessages: AiMessage[],
    existingMessages: AiMessage[] | undefined,
  ) {
    if (!existingMessages?.length) {
      return loadedMessages;
    }
    const loadedRequestIds = new Set(
      loadedMessages.map((message) => message.requestId).filter(Boolean),
    );
    const localOnlyMessages = existingMessages.filter(
      (message) => !loadedRequestIds.has(message.requestId),
    );
    return [...loadedMessages, ...localOnlyMessages];
  }

  async function deactivateCanvas() {
    void interruptActive().catch(() => undefined);
    activationSequence++;
    activeShellId.value = null;
    newFlowMode.value = false;
    pendingCanvasCommand.value = null;
    pendingCanvasPatchCommand.value = null;
    revision.value++;
  }

  function setDraft(value: string) {
    const state = activeState.value;
    if (nodeContext.value) {
      if (nodeState.value) {
        nodeState.value.draft = value;
      } else {
        nodeDraft.value = value;
      }
      revision.value++;
      return;
    }
    if (state) {
      state.draft = value;
      revision.value++;
    } else {
      globalDraft.value = value;
    }
  }

  function startRequest(requestId: string): RequestToken {
    const state = activeState.value;
    if (nodeContext.value) {
      const state = nodeState.value;
      if (state) {
        state.abortController?.abort();
        state.abortController = new AbortController();
        state.requestId = requestId;
        state.loading = true;
      } else {
        nodeAbortController?.abort();
        nodeAbortController = new AbortController();
        nodeRequestId = requestId;
        nodeLoading.value = true;
      }
      revision.value++;
      return {
        activation: activationSequence,
        detached: true,
        requestId,
        shellId: activeShellId.value,
      };
    }
    if (state) {
      state.abortController?.abort();
      state.abortController = new AbortController();
      state.requestId = requestId;
      state.loading = true;
      revision.value++;
    } else {
      globalAbortController?.abort();
      globalAbortController = new AbortController();
      globalRequestId = requestId;
      globalLoading.value = true;
    }
    return {
      activation: activationSequence,
      detached: !activeState.value,
      requestId,
      shellId: activeShellId.value,
    };
  }

  async function interruptActive() {
    const state = activeState.value;
    if (nodeContext.value) {
      const state = nodeState.value;
      if (state?.requestId) {
        const requestId = state.requestId;
        const partialContent =
          [...state.messages].reverse().find(
            (message) =>
              message.role === 'assistant' && message.requestId === requestId,
          )?.content ?? '';
        state.abortController?.abort();
        state.loading = false;
        state.requestId = undefined;
        revision.value++;
        await api.interrupt(state.session.id, { partialContent, requestId });
        return;
      }
      nodeAbortController?.abort();
      nodeAbortController = undefined;
      nodeRequestId = undefined;
      nodeLoading.value = false;
      return;
    }
    if (!state?.requestId) {
      globalAbortController?.abort();
      globalAbortController = undefined;
      globalRequestId = undefined;
      globalLoading.value = false;
      return;
    }
    const requestId = state.requestId;
    const partialContent =
      [...state.messages].reverse().find(
        (message) =>
          message.role === 'assistant' && message.requestId === requestId,
      )?.content ?? '';
    state.abortController?.abort();
    state.loading = false;
    state.requestId = undefined;
    revision.value++;
    await api.interrupt(state.session.id, { partialContent, requestId });
  }

  function acceptEvent(token: RequestToken, event: AiSseEvent) {
    if (
      token.activation !== activationSequence ||
      (!token.detached && token.shellId !== activeShellId.value)
    ) {
      return;
    }
    const state = activeState.value;
    if (!state) {
      if (nodeContext.value) {
        const activeNodeRequestId = nodeState.value?.requestId ?? nodeRequestId;
        if (activeNodeRequestId !== token.requestId) return;
        acceptNodeEvent(token, event);
        return;
      }
      if (globalRequestId !== token.requestId) return;
      acceptGlobalEvent(token, event);
      return;
    }
    if (state.requestId !== token.requestId) return;

    switch (event.type) {
      case 'canvas_xml': {
        if (event.payload.shellId === state.session.shellId) {
          const assistant = ensureAssistantMessage(
            state.messages,
            token.requestId,
            {
              roundNo: state.session.currentRound,
              sessionId: state.session.id,
            },
          );
          assistant.id = event.payload.messageId;
          assistant.extractedXml = event.payload.xml;
          rememberConfigTasks(event.payload.configTasks);
          assistant.flowConfiguration = flowConfiguration(event.payload);
          assistant.interaction = messageInteraction(event.payload);
          if (autoApplyCanvasRequestIds.has(token.requestId)) {
            void autoApplyCanvasCommand(event.payload, token.requestId);
          } else {
            pendingCanvasCommand.value = event.payload;
          }
        }
        break;
      }
      case 'canvas_patch': {
        if (event.payload.shellId === state.session.shellId) {
          pendingCanvasPatchCommand.value = event.payload;
          const assistant = [...state.messages].reverse().find(
            (message) =>
              message.role === 'assistant' &&
              message.requestId === token.requestId,
          );
          if (assistant) {
            assistant.id = event.payload.messageId;
            assistant.canvasPatch = event.payload;
            assistant.interaction = messageInteraction(event.payload);
          }
        }
        break;
      }
      case 'text': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.content += event.payload.content;
        assistant.interaction = messageInteraction(event.payload);
        break;
      }
      case 'ask_clarification': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.clarification = event.payload;
        break;
      }
      case 'flow_plan': {
        rememberFlowPlan(event.payload);
        pendingFlowPlanWarnings.value = event.payload.warnings ?? [];
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.flowPlan = event.payload;
        break;
      }
      case 'component_config_requirements': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.content = event.payload.reason ?? assistant.content;
        assistant.componentConfigRequirements = event.payload;
        break;
      }
      case 'create_shell_request': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.createShellRequest = event.payload;
        break;
      }
      case 'select_metadata_tables': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.metadataTableSelection = event.payload;
        break;
      }
      case 'select_metadata_fields': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.metadataFieldSelection = event.payload;
        break;
      }
      case 'validation_summary': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.validationSummary = event.payload;
        break;
      }
      case 'flow_repair_result': {
        const assistant = ensureAssistantMessage(
          state.messages,
          token.requestId,
          {
            roundNo: state.session.currentRound,
            sessionId: state.session.id,
          },
        );
        assistant.content = assistant.content || '流程修复已执行。';
        rememberRepairResult(event.payload);
        assistant.flowRepairResult = event.payload;
        break;
      }
      case 'stage_progress': {
        if (
          event.payload.sessionId === state.session.id &&
          event.payload.shellId === state.session.shellId
        ) {
          state.orchestration = event.payload;
          state.session.orchestrationStage = event.payload.stage;
          state.session.orchestrationContext = JSON.stringify(
            event.payload.context ?? {},
          );
        }
        break;
      }
      case 'done': {
        state.loading = false;
        state.requestId = undefined;
        autoApplyCanvasRequestIds.delete(token.requestId);
        for (const message of state.messages) {
          if (
            message.role === 'assistant' &&
            message.requestId === token.requestId &&
            message.status === 'streaming'
          ) {
            message.status = 'completed';
          }
        }
        break;
      }
      case 'error': {
        state.loading = false;
        state.requestId = undefined;
        autoApplyCanvasRequestIds.delete(token.requestId);
        state.messages.push({
          content: event.payload.message,
          id: -Date.now(),
          requestId: token.requestId,
          role: 'assistant',
          roundNo: state.session.currentRound,
          sessionId: state.session.id,
          status: 'failed',
        });
        break;
      }
    }
    revision.value++;
  }

  function acceptGlobalEvent(token: RequestToken, event: AiSseEvent) {
    switch (event.type) {
      case 'text': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.content += event.payload.content;
        break;
      }
      case 'ask_clarification': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.clarification = event.payload;
        break;
      }
      case 'flow_plan': {
        rememberFlowPlan(event.payload);
        pendingFlowPlanWarnings.value = event.payload.warnings ?? [];
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.flowPlan = event.payload;
        break;
      }
      case 'component_config_requirements': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.content = event.payload.reason ?? assistant.content;
        assistant.componentConfigRequirements = event.payload;
        break;
      }
      case 'create_shell_request': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.createShellRequest = event.payload;
        break;
      }
      case 'select_metadata_tables': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.metadataTableSelection = event.payload;
        break;
      }
      case 'select_metadata_fields': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.metadataFieldSelection = event.payload;
        break;
      }
      case 'validation_summary': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.validationSummary = event.payload;
        break;
      }
      case 'flow_repair_result': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: 0,
          },
        );
        assistant.content = assistant.content || '流程修复已执行。';
        assistant.flowRepairResult = event.payload;
        break;
      }
      case 'stage_progress':
      case 'canvas_xml': {
        if (event.type === 'canvas_xml') {
          const assistant = ensureAssistantMessage(
            globalMessages.value,
            token.requestId,
            {
              roundNo: 0,
              sessionId: event.payload.sessionId,
            },
          );
          assistant.id = event.payload.messageId;
          assistant.extractedXml = event.payload.xml;
          rememberConfigTasks(event.payload.configTasks);
          assistant.flowConfiguration = flowConfiguration(event.payload);
          assistant.interaction = messageInteraction(event.payload);
          if (autoApplyCanvasRequestIds.has(token.requestId)) {
            void autoApplyCanvasCommand(event.payload, token.requestId);
          } else if (event.payload.shellId === activeShellId.value) {
            pendingCanvasCommand.value = event.payload;
          }
        }
        break;
      }
      case 'canvas_patch': {
        const assistant = ensureAssistantMessage(
          globalMessages.value,
          token.requestId,
          {
            roundNo: 0,
            sessionId: event.payload.sessionId,
          },
        );
        assistant.id = event.payload.messageId;
        assistant.canvasPatch = event.payload;
        assistant.interaction = messageInteraction(event.payload);
        if (event.payload.shellId === activeShellId.value) {
          pendingCanvasPatchCommand.value = event.payload;
        }
        break;
      }
      case 'done': {
        globalLoading.value = false;
        globalRequestId = undefined;
        autoApplyCanvasRequestIds.delete(token.requestId);
        for (const message of globalMessages.value) {
          if (
            message.role === 'assistant' &&
            message.requestId === token.requestId &&
            message.status === 'streaming'
          ) {
            message.status = 'completed';
          }
        }
        break;
      }
      case 'error': {
        globalLoading.value = false;
        globalRequestId = undefined;
        autoApplyCanvasRequestIds.delete(token.requestId);
        const message = globalMessage(
          token.requestId,
          'assistant',
          event.payload.message,
        );
        message.status = 'failed';
        globalMessages.value.push(message);
        break;
      }
    }
    revision.value++;
  }

  function acceptNodeEvent(token: RequestToken, event: AiSseEvent) {
    const targetMessages = nodeState.value?.messages ?? nodeMessages.value;
    const session = nodeState.value?.session;
    const context = {
      roundNo: session?.currentRound ?? 0,
      sessionId: session?.id ?? 0,
    };
    switch (event.type) {
      case 'text': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.content += event.payload.content;
        break;
      }
      case 'ask_clarification': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.clarification = event.payload;
        break;
      }
      case 'flow_plan': {
        rememberFlowPlan(event.payload);
        pendingFlowPlanWarnings.value = event.payload.warnings ?? [];
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.flowPlan = event.payload;
        break;
      }
      case 'component_config_requirements': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.content = event.payload.reason ?? assistant.content;
        assistant.componentConfigRequirements = event.payload;
        break;
      }
      case 'node_form_suggestion': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.formSuggestion = event.payload;
        assistant.interaction = messageInteraction(event.payload);
        if (onFormSuggestion.value) {
          onFormSuggestion.value(event.payload);
        }
        break;
      }
      case 'select_metadata_tables': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.metadataTableSelection = event.payload;
        break;
      }
      case 'select_metadata_fields': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.metadataFieldSelection = event.payload;
        break;
      }
      case 'validation_summary': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.validationSummary = event.payload;
        break;
      }
      case 'flow_repair_result': {
        const assistant = ensureAssistantMessage(
          targetMessages,
          token.requestId,
          context,
        );
        assistant.content = assistant.content || '流程修复已执行。';
        rememberRepairResult(event.payload);
        assistant.flowRepairResult = event.payload;
        break;
      }
      case 'done': {
        if (nodeState.value) {
          nodeState.value.loading = false;
          nodeState.value.requestId = undefined;
        } else {
          nodeLoading.value = false;
          nodeRequestId = undefined;
        }
        for (const message of targetMessages) {
          if (
            message.role === 'assistant' &&
            message.requestId === token.requestId &&
            message.status === 'streaming'
          ) {
            message.status = 'completed';
          }
        }
        break;
      }
      case 'error': {
        if (nodeState.value) {
          nodeState.value.loading = false;
          nodeState.value.requestId = undefined;
        } else {
          nodeLoading.value = false;
          nodeRequestId = undefined;
        }
        const message = globalMessage(
          token.requestId,
          'assistant',
          event.payload.message,
        );
        message.status = 'failed';
        targetMessages.push({
          ...message,
          roundNo: context.roundNo,
          sessionId: context.sessionId,
        });
        break;
      }
      case 'canvas_patch':
      case 'canvas_xml':
      case 'create_shell_request':
      case 'stage_progress':
      {
        break;
      }
    }
    revision.value++;
  }

  async function sendMessage(
    text: string,
    shellVersionOrOptions: number | SendMessageOptions = 0,
    extraOptions: Omit<SendMessageOptions, 'shellVersion'> = {},
  ) {
    const trimmed = text.trim();
    if (!trimmed || !api.stream) return;
    const state = activeState.value;
    const requestId = globalThis.crypto?.randomUUID?.() ?? `${Date.now()}`;
    const options =
      typeof shellVersionOrOptions === 'number'
        ? { ...extraOptions, shellVersion: shellVersionOrOptions }
        : shellVersionOrOptions;
    if (options.autoApplyCanvas) {
      autoApplyCanvasRequestIds.add(requestId);
    }
    if (!state) {
      const activeNodeState = nodeContext.value ? nodeState.value : null;
      const targetMessages = activeNodeState
        ? activeNodeState.messages
        : nodeContext.value
          ? nodeMessages.value
          : globalMessages.value;
      if (activeNodeState) {
        if (!options.systemAction) {
          if (!nodeContext.value) rememberOriginalUserMessage(trimmed, options.systemAction);
          targetMessages.push({
            content: trimmed,
            id: -Date.now(),
            requestId,
            role: 'user',
            roundNo: activeNodeState.session.currentRound,
            sessionId: activeNodeState.session.id,
            status: 'completed',
          });
        }
        activeNodeState.draft = '';
      } else {
        if (!options.systemAction) {
          if (!nodeContext.value) rememberOriginalUserMessage(trimmed, options.systemAction);
          targetMessages.push(globalMessage(requestId, 'user', trimmed));
        }
      }
      if (nodeContext.value) {
        nodeDraft.value = '';
      } else {
        globalDraft.value = '';
      }
      const token = startRequest(requestId);
      try {
        await api.stream(
          createRequest({
            message: trimmed,
            options,
            requestId,
            state: null,
          }),
          (activeNodeState?.abortController ??
            (nodeContext.value
              ? nodeAbortController
              : globalAbortController))!.signal,
          (event) => acceptEvent(token, event),
        );
      } catch (error) {
        autoApplyCanvasRequestIds.delete(requestId);
        if (activeNodeState) {
          activeNodeState.loading = false;
          activeNodeState.requestId = undefined;
        } else if (nodeContext.value) {
          nodeLoading.value = false;
          nodeRequestId = undefined;
        } else {
          globalLoading.value = false;
          globalRequestId = undefined;
        }
        throw error;
      }
      return;
    }
    if (!options.systemAction) {
      rememberOriginalUserMessage(trimmed, options.systemAction);
      state.messages.push({
        content: trimmed,
        id: -Date.now(),
        requestId,
        role: 'user',
        roundNo: state.session.currentRound,
        sessionId: state.session.id,
        status: 'completed',
      });
    }
    state.draft = '';
    const token = startRequest(requestId);
    const signal = state.abortController!.signal;
    try {
      await api.stream(
        createRequest({
          message: trimmed,
          options,
          requestId,
          state,
        }),
        signal,
        (event) => acceptEvent(token, event),
      );
    } catch (error) {
      autoApplyCanvasRequestIds.delete(requestId);
      state.loading = false;
      state.requestId = undefined;
      revision.value++;
      throw error;
    }
  }

  async function sendClarificationAnswer(
    clarification: ClarificationPayload,
    option: ClarificationOption,
    options: SendMessageOptions = {},
  ) {
    const label = String(option.label ?? option.field ?? option.value ?? '');
    const answer: ClarificationAnswer = {
      metadata: option.metadata,
      memoryType: clarification.memoryType,
      question: clarification.question,
      questionId: clarification.questionId,
      selectedLabel: label,
      selectedValue: option.value,
    };
    await sendMessage(label, {
      ...options,
      clarificationAnswer: answer,
    });
  }

  async function sendTableSelection(
    tableMetadataIds: number[],
    options: SendMessageOptions = {},
  ) {
    await sendMessage('已选择数据表', {
      ...options,
      orchestrationContext: {
        ...(options.orchestrationContext ?? {}),
        selectedTableMetadataIds: tableMetadataIds,
      },
      orchestrationStage: 'CONFIRM_TABLES',
    });
  }

  async function sendFieldSelection(
    fieldMetadataIds: number[],
    options: SendMessageOptions = {},
  ) {
    await sendMessage('已选择字段', {
      ...options,
      orchestrationContext: {
        ...(options.orchestrationContext ?? {}),
        selectedFieldMetadataIds: fieldMetadataIds,
      },
      orchestrationStage: 'CONFIRM_FIELDS',
    });
  }

  async function applyFlowToCanvas(
    answers: Record<string, Record<string, unknown>>,
    options: SendMessageOptions = {},
  ) {
    const shouldApplyFlow = Boolean(answers.__applyFlowToCanvas?.enabled);
    await sendMessage(shouldApplyFlow ? '__APPLY_FLOW_TO_CANVAS__' : '已补充组件配置', {
      ...options,
      autoApplyCanvas: shouldApplyFlow,
      orchestrationContext: {
        ...(options.orchestrationContext ?? {}),
        ...(shouldApplyFlow
          ? { deferComponentConfigToNodeDialog: true }
          : { componentConfigAnswers: answers }),
      },
      orchestrationStage: 'PLAN_FLOW',
      systemAction: shouldApplyFlow,
    });
  }

  async function runFlowRepair(
    repairActions: FlowRepairActionPayload[],
    options: SendMessageOptions = {},
  ) {
    await sendMessage('__RUN_FLOW_REPAIR__', {
      ...options,
      orchestrationContext: mergeContext(
        globalPlanningContext(),
        options.orchestrationContext,
      ),
      repairActions,
      systemAction: true,
    });
  }

  function attachGlobalDraftToShell(shellId: number) {
    const state = sessions.get(shellId);
    if (!state || globalMessages.value.length === 0) {
      return;
    }
    const existingRequestIds = new Set(
      state.messages.map((message) => message.requestId),
    );
    const carriedMessages = globalMessages.value
      .filter((message) => !existingRequestIds.has(message.requestId))
      .map((message, index) => ({
        ...message,
        id: message.id > 0 ? -Date.now() - index : message.id,
        roundNo: state.session.currentRound,
        sessionId: state.session.id,
      }));
    state.messages.push(...carriedMessages);
    const carriedFlowPlan = [...carriedMessages]
      .reverse()
      .find((message) => message.flowPlan)?.flowPlan;
    const hasConfigRequirement = state.messages.some(
      (message) => message.componentConfigRequirements,
    );
    if (carriedFlowPlan && !hasConfigRequirement) {
      state.messages.push({
        componentConfigRequirements: {
          components: carriedFlowPlan.components ?? [],
          componentTypes:
            carriedFlowPlan.components?.map(
              (component) => component.componentType,
            ) ?? [],
          reason: '流程已规划，具体数据源、表、字段和规则将在对应节点中逐步确认。',
        },
        content: '',
        id: -Date.now() - state.messages.length,
        requestId: globalThis.crypto?.randomUUID?.() ?? `${Date.now()}`,
        role: 'assistant',
        roundNo: state.session.currentRound,
        sessionId: state.session.id,
        status: 'completed',
      });
    }
    refreshGlobalPlanningContext();
    revision.value++;
  }

  function attachGlobalDraftToActiveShell() {
    const shellId = activeShellId.value;
    if (shellId == null) {
      return;
    }
    attachGlobalDraftToShell(shellId);
  }

  function appendNodeFormSuggestion(payload: FormSuggestionPayload) {
    const targetMessages = nodeState.value?.messages ?? nodeMessages.value;
    const session = nodeState.value?.session;
    const requestId = payload.requestId ?? globalThis.crypto?.randomUUID?.() ?? `${Date.now()}`;
    targetMessages.push({
      content: '',
      formSuggestion: payload,
      id: -Date.now() - targetMessages.length,
      interaction: messageInteraction(payload),
      requestId,
      role: 'assistant',
      roundNo: session?.currentRound ?? 0,
      sessionId: session?.id ?? 0,
      status: 'completed',
    });
    revision.value++;
  }

  function globalMessage(
    requestId: string,
    role: 'assistant' | 'user',
    content: string,
  ): AiMessage {
    return {
      content,
      id: -Date.now() - globalMessages.value.length,
      requestId,
      role,
      roundNo: 0,
      sessionId: 0,
      status: 'completed',
    };
  }

  async function clearActive() {
    if (nodeContext.value) {
      if (nodeState.value) {
        const session = await api.clear(nodeState.value.session.id);
        nodeState.value.session = session;
        nodeState.value.messages = [];
        nodeState.value.draft = '';
        nodeState.value.loading = false;
        nodeState.value.requestId = undefined;
      } else {
        nodeMessages.value = [];
        nodeDraft.value = '';
        nodeLoading.value = false;
        nodeRequestId = undefined;
      }
      revision.value++;
      return;
    }
    const state = activeState.value;
    if (!state) {
      // 全局 AI 对话框：无 canvas session，清空全局消息
      globalAbortController?.abort();
      globalAbortController = undefined;
      globalRequestId = undefined;
      globalMessages.value = [];
      globalDraft.value = '';
      globalLoading.value = false;
      revision.value++;
      return;
    }
    const session = await api.clear(state.session.id);
    state.session = session;
    state.messages = [];
    state.draft = '';
    revision.value++;
  }

  async function refreshHistory() {
    history.value = await api.getHistory();
  }

  function startNewFlowConversation() {
    const state = activeState.value;
    state?.abortController?.abort();
    globalAbortController?.abort();
    nodeAbortController?.abort();
    globalMessages.value = [];
    globalDraft.value = '';
    globalLoading.value = false;
    globalRequestId = undefined;
    newFlowMode.value = true;
    nodeContext.value = null;
    nodeState.value = null;
    revision.value++;
  }

  function focusCurrentCanvasConversation() {
    if (!newFlowMode.value && !nodeContext.value) {
      return;
    }
    newFlowMode.value = false;
    nodeContext.value = null;
    revision.value++;
  }

  async function startNodeConversation(context: AiNodeChatContext) {
    if (isSameNodeSession(nodeState.value, context)) {
      nodeAbortController?.abort();
      nodeRequestId = undefined;
      nodeLoading.value = false;
      refreshGlobalPlanningContext();
      nodeContext.value = context;
      newFlowMode.value = false;
      revision.value++;
      return;
    }
    nodeAbortController?.abort();
    nodeMessages.value = [];
    nodeDraft.value = '';
    nodeLoading.value = Boolean(api.getOrCreateNode && activeShellId.value != null);
    nodeRequestId = undefined;
    refreshGlobalPlanningContext();
    nodeContext.value = context;
    nodeState.value = null;
    newFlowMode.value = false;
    revision.value++;
    if (activeShellId.value == null || !api.getOrCreateNode) {
      nodeLoading.value = false;
      return;
    }
    const activation = activationSequence;
    try {
      const session = await api.getOrCreateNode(activeShellId.value, context);
      const loadedMessages = (await api.getMessages(session.id)).map(
        normalizeMessage,
      );
      const currentContext = nodeContext.value;
      const contextStillValid =
        currentContext !== null &&
        currentContext.componentType === context.componentType &&
        String(currentContext.nodeId ?? '') === String(context.nodeId ?? '');
      if (
        activation !== activationSequence ||
        activeShellId.value !== session.shellId ||
        !contextStillValid
      ) {
        return;
      }
      nodeState.value = {
        draft: '',
        loading: false,
        messages: loadedMessages,
        session,
      };
    } finally {
      nodeLoading.value = false;
      revision.value++;
    }
  }

  function isSameNodeSession(
    state: SessionState | null,
    context: AiNodeChatContext,
  ) {
    if (!state || state.session.shellId !== activeShellId.value) {
      return false;
    }
    const stateKey = String(state.session.componentKey ?? '');
    const contextKey = String(context.nodeId ?? '');
    return (
      stateKey === contextKey &&
      String(state.session.componentType ?? '') === String(context.componentType ?? '')
    );
  }

  function updateNodeConversationContext(context: AiNodeChatContext | null) {
    if (!context) {
      nodeContext.value = null;
      nodeState.value = null;
      nodeMessages.value = [];
      nodeDraft.value = '';
      nodeLoading.value = false;
      nodeRequestId = undefined;
      revision.value++;
      return;
    }
    if (!nodeContext.value) return;
    if (
      nodeContext.value.componentType !== context.componentType ||
      nodeContext.value.nodeId !== context.nodeId
    ) {
      return;
    }
    nodeContext.value = context;
    revision.value++;
  }

  function registerCanvas(binding: CanvasBinding) {
    stopCanvasReadyWatch?.();
    stopCanvasReadyWatch = null;
    canvasBinding.value = binding;
    if (binding.isReady) {
      stopCanvasReadyWatch = watch(
        binding.isReady,
        (ready) => {
          if (ready) {
            void applyPendingCanvasCommandForBinding(binding.instanceId);
          }
        },
        { immediate: true },
      );
    } else {
      void applyPendingCanvasCommandForBinding(binding.instanceId);
    }
  }

  function unregisterCanvas(instanceId: symbol) {
    if (canvasBinding.value?.instanceId === instanceId) {
      stopCanvasReadyWatch?.();
      stopCanvasReadyWatch = null;
      canvasBinding.value = null;
    }
  }

  function syncCanvasSavedVersion(shellId: number, version?: number) {
    if (version != null && canvasBinding.value?.shellId === shellId) {
      canvasBinding.value.version.value = version;
    }
    if (pendingCanvasCommand.value?.shellId === shellId) {
      pendingCanvasCommand.value = null;
      pendingFlowPlanWarnings.value = [];
    }
    if (pendingCanvasPatchCommand.value?.shellId === shellId) {
      pendingCanvasPatchCommand.value = null;
    }
    revision.value++;
  }

  async function applyPendingCanvasCommandForBinding(instanceId: symbol) {
    const command = pendingCanvasCommand.value;
    const binding = canvasBinding.value;
    if (!command || !binding || binding.instanceId !== instanceId) {
      return;
    }
    if (command.shellId !== binding.shellId) {
      return;
    }
    try {
      await applyCanvasCommand(command);
    } catch {
      // Keep the command pending for explicit retry when the canvas is not ready
      // or when the shell version has changed.
    }
  }

  function requireCanvasBinding(command: CanvasXmlCommand) {
    assertCanvasTarget({
      activeShellId: activeShellId.value,
      bindingShellId: canvasBinding.value?.shellId,
      commandShellId: command.shellId,
      sessionShellId:
        activeSession.value?.shellId ?? focusedCanvasSession.value?.shellId,
    });
    return canvasBinding.value!;
  }

  async function autoApplyCanvasCommand(command: CanvasXmlCommand, requestId: string) {
    try {
      await applyCanvasCommand(command);
    } catch (error: any) {
      pendingCanvasCommand.value = command;
      const targetState = activeState.value;
      const targetMessages = targetState?.messages ?? globalMessages.value;
      const assistant = ensureAssistantMessage(targetMessages, requestId, {
        roundNo: targetState?.session.currentRound ?? 0,
        sessionId: command.sessionId,
      });
      assistant.status = 'failed';
      assistant.errorMessage = error?.message || '应用到流程失败';
    } finally {
      autoApplyCanvasRequestIds.delete(requestId);
      revision.value++;
    }
  }

  async function applyCanvasCommand(
    command: CanvasXmlCommand,
    options: { force?: boolean } = {},
  ) {
    const binding = requireCanvasBinding(command);
    if (binding.isReady && !binding.isReady.value) {
      throw new Error('画布尚未初始化完成');
    }
    if (
      !options.force &&
      command.baseShellVersion != null &&
      command.baseShellVersion !== binding.version.value
    ) {
      throw new Error('AI_CANVAS_VERSION_CONFLICT');
    }
    binding.applyXml(command.xml);
    if (binding.applyWarnings && pendingFlowPlanWarnings.value.length > 0) {
      binding.applyWarnings(pendingFlowPlanWarnings.value);
    }
    if (!api.saveCanvas || !api.markApplied) {
      throw new Error('AI 画布保存服务未配置');
    }
    const saved = await api.saveCanvas({
      content: binding.exportCompressedXml(),
      id: binding.shellId,
      version: binding.version.value,
    });
    if (saved.version != null) {
      binding.version.value = saved.version;
    }
    await api.markApplied(command.sessionId, command.messageId);
    pendingCanvasCommand.value = null;
    pendingFlowPlanWarnings.value = [];
  }

  async function applyCanvasPatchCommand(command: CanvasPatchCommand) {
    const binding = requireCanvasBinding({
      messageId: command.messageId,
      sessionId: command.sessionId,
      shellId: command.shellId,
      xml: '',
    });
    if (binding.isReady && !binding.isReady.value) {
      throw new Error('画布尚未初始化完成');
    }
    if (!binding.applyPatch) {
      throw new Error('当前画布暂不支持节点级补丁');
    }
    binding.applyPatch(command);
    if (!api.saveCanvas || !api.markApplied) {
      throw new Error('AI 画布保存服务未配置');
    }
    const saved = await api.saveCanvas({
      content: binding.exportCompressedXml(),
      id: binding.shellId,
      version: binding.version.value,
    });
    if (saved.version != null) {
      binding.version.value = saved.version;
    }
    await api.markApplied(command.sessionId, command.messageId);
    pendingCanvasPatchCommand.value = null;
  }

  function setTransparencyLevel(level: TransparencyLevel) {
    transparencyLevel.value = level;
  }

  function createRequest({
    message,
    options,
    requestId,
    state,
  }: {
    message: string;
    options: SendMessageOptions;
    requestId: string;
    state: null | SessionState;
  }): AiChatRequest {
    const planningContext = globalPlanningContext();
    const request: AiChatRequest = {
      message,
      projectId: options.projectId,
      requestId,
      systemAction: options.systemAction,
      transparencyLevel: transparencyLevel.value,
    };
    if (nodeContext.value && activeShellId.value != null) {
      const state = nodeState.value;
      if (state) {
        request.sessionId = state.session.id;
        request.shellId = state.session.shellId;
        request.shellVersion = options.shellVersion ?? 0;
        request.orchestrationContext = {
          ...planningContext,
          nodeChatContext: nodeContext.value,
          nodeScopedConversation: true,
          ...(options.orchestrationContext ?? {}),
        };
        const snapshot = getCanvasSnapshot(state.session.shellId);
        if (snapshot) request.canvasSnapshot = snapshot;
      } else {
        const session = focusedCanvasSession.value;
        if (session) {
          request.sessionId = session.id;
          request.shellId = session.shellId;
          request.shellVersion = options.shellVersion ?? 0;
          request.orchestrationContext = {
            ...planningContext,
            nodeChatContext: nodeContext.value,
            nodeScopedConversation: true,
            ...(options.orchestrationContext ?? {}),
          };
          const snapshot = getCanvasSnapshot(session.shellId);
          if (snapshot) request.canvasSnapshot = snapshot;
        }
      }
    } else if (state) {
      request.sessionId = state.session.id;
      request.shellId = state.session.shellId;
      request.shellVersion = options.shellVersion ?? 0;
      if (options.orchestrationStage) {
        request.orchestrationStage = options.orchestrationStage;
        request.orchestrationContext = mergeContext(
          planningContext,
          options.orchestrationContext,
        );
      } else if (state.orchestration?.stage) {
        request.orchestrationStage = state.orchestration.stage;
        request.orchestrationContext = {
          ...planningContext,
          ...(state.orchestration.context ?? {}),
          ...(options.orchestrationContext ?? {}),
        };
      } else if (state.session.orchestrationStage) {
        request.orchestrationStage = state.session.orchestrationStage;
        request.orchestrationContext = {
          ...planningContext,
          ...(parseOrchestrationContext(state.session.orchestrationContext) ??
            {}),
          ...(options.orchestrationContext ?? {}),
        };
      } else {
        request.orchestrationContext = mergeContext(
          planningContext,
          options.orchestrationContext,
        );
      }
      const snapshot = getCanvasSnapshot(state.session.shellId);
      if (snapshot) request.canvasSnapshot = snapshot;
    } else if (focusedCanvasSession.value) {
      request.sessionId = focusedCanvasSession.value.id;
      request.shellId = focusedCanvasSession.value.shellId;
      request.shellVersion = options.shellVersion ?? 0;
      request.orchestrationStage = options.orchestrationStage;
      request.orchestrationContext = mergeContext(
        planningContext,
        options.orchestrationContext,
      );
      const snapshot = getCanvasSnapshot(focusedCanvasSession.value.shellId);
      if (snapshot) request.canvasSnapshot = snapshot;
    } else {
      request.orchestrationContext = mergeContext(
        planningContext,
        options.orchestrationContext,
      );
    }
    if (options.datasourceId != null) {
      request.datasourceId = options.datasourceId;
    }
    if (options.clarificationAnswer) {
      request.clarificationAnswer = options.clarificationAnswer;
    }
    if (options.repairActions) {
      request.repairActions = options.repairActions;
    }
    if (options.repairPlan) {
      request.repairPlan = options.repairPlan;
    }
    return request;
  }

  function globalPlanningContext(): Record<string, unknown> {
    const context = latestGlobalPlanningContext.value;
    return {
      ...(context.flowPlan ? { flowPlan: context.flowPlan } : {}),
      ...(context.originalUserMessage
        ? { originalUserMessage: context.originalUserMessage }
        : {}),
    };
  }

  function mergeContext(
    primary: Record<string, unknown> | undefined,
    override: Record<string, unknown> | undefined,
  ): Record<string, unknown> | undefined {
    const merged = {
      ...(primary ?? {}),
      ...(override ?? {}),
    };
    return Object.keys(merged).length > 0 ? merged : undefined;
  }

  function getCanvasSnapshot(shellId: number) {
    const binding = canvasBinding.value;
    if (!binding || binding.shellId !== shellId) return undefined;
    if (binding.isReady && !binding.isReady.value) return undefined;
    return binding.exportCompressedXml();
  }

  function ensureAssistantMessage(
    targetMessages: AiMessage[],
    requestId: string,
    context: { roundNo: number; sessionId: number },
  ) {
    let assistant = [...targetMessages].reverse().find(
      (message) =>
        message.role === 'assistant' && message.requestId === requestId,
    );
    if (!assistant) {
      assistant = {
        content: '',
        id: -Date.now() - targetMessages.length,
        requestId,
        role: 'assistant',
        roundNo: context.roundNo,
        sessionId: context.sessionId,
        status: 'streaming',
      };
      targetMessages.push(assistant);
    }
    return assistant;
  }

  function normalizeMessage(message: AiMessage): AiMessage {
    if (message.commandType === 'ask_clarification') {
      if (message.clarification) return message;
      const clarification = parseCommandPayload<ClarificationPayload>(
        message.commandPayload,
        (parsed) =>
          typeof parsed.question === 'string' && Array.isArray(parsed.options),
      );
      return clarification ? { ...message, clarification } : message;
    }
    if (message.commandType === 'select_metadata_tables') {
      if (message.metadataTableSelection) return message;
      const metadataTableSelection = parseCommandPayload<MetadataTableSelectionPayload>(
        message.commandPayload,
        (parsed) => Array.isArray(parsed.tabs),
      );
      return metadataTableSelection
        ? { ...message, metadataTableSelection }
        : message;
    }
    if (message.commandType === 'select_metadata_fields') {
      if (message.metadataFieldSelection) return message;
      const metadataFieldSelection = parseCommandPayload<MetadataFieldSelectionPayload>(
        message.commandPayload,
        (parsed) => Array.isArray(parsed.fieldGroups),
      );
      return metadataFieldSelection
        ? { ...message, metadataFieldSelection }
        : message;
    }
    if (message.commandType === 'flow_plan') {
      if (message.flowPlan) return message;
      const flowPlan = parseCommandPayload<FlowPlanPayload>(
        message.commandPayload,
        (parsed) => Array.isArray(parsed.components),
      );
      return flowPlan ? { ...message, flowPlan } : message;
    }
    if (message.commandType === 'component_config_requirements') {
      if (message.componentConfigRequirements) return message;
      const componentConfigRequirements =
        parseCommandPayload<ComponentConfigRequirementsPayload>(
        message.commandPayload,
        (parsed) =>
          Array.isArray(parsed.components) ||
          Array.isArray(parsed.popupRequirements) ||
          Array.isArray(parsed.flowRelationRequirements),
      );
      return componentConfigRequirements
        ? { ...message, componentConfigRequirements }
        : message;
    }
    if (message.commandType === 'validation_summary') {
      if (message.validationSummary) return message;
      const validationSummary = parseCommandPayload<ValidationSummaryPayload>(
        message.commandPayload,
        (parsed) => typeof parsed.status === 'string',
      );
      return validationSummary ? { ...message, validationSummary } : message;
    }
    if (message.commandType === 'flow_repair_result') {
      if (message.flowRepairResult) return message;
      const flowRepairResult = parseCommandPayload<FlowRepairResultPayload>(
        message.commandPayload,
        (parsed) =>
          Array.isArray(parsed.updatedTasks) ||
          Array.isArray(parsed.executionResults) ||
          Array.isArray(parsed.nodeFormPatches) ||
          Boolean(parsed.finalReport) ||
          Boolean(parsed.postRepairPlan),
      );
      if (!flowRepairResult) return message;
      rememberRepairResult(flowRepairResult);
      return {
        ...message,
        content: message.content?.trim()
          ? message.content
          : '流程修复结果已返回。',
        flowRepairResult,
      };
    }
    if (message.commandType === 'node_form_suggestion') {
      if (message.formSuggestion) return message;
      const formSuggestion = parseCommandPayload<FormSuggestionPayload>(
        message.commandPayload,
        (parsed) => Array.isArray(parsed.suggestions),
      );
      return formSuggestion
        ? { ...message, formSuggestion, interaction: messageInteraction(formSuggestion) }
        : message;
    }
    if (message.commandType === 'canvas_patch') {
      if (message.canvasPatch) return message;
      const canvasPatch = parseCommandPayload<CanvasPatchCommand>(
        message.commandPayload,
        (parsed) => Array.isArray(parsed.patches),
      );
      return canvasPatch
        ? { ...message, canvasPatch, interaction: messageInteraction(canvasPatch) }
        : message;
    }
    if (message.commandType === 'canvas_xml' && message.extractedXml) {
      const canvasCommand = parseCommandPayload<CanvasXmlCommand>(
        message.commandPayload,
        (parsed) => typeof parsed.xml === 'string',
      );
      const normalized = canvasCommand
        ? {
            ...message,
            extractedXml: canvasCommand.xml || message.extractedXml,
            flowConfiguration: flowConfiguration(canvasCommand),
            interaction: messageInteraction(canvasCommand),
          }
        : message;
      if (canvasCommand) {
        rememberConfigTasks(canvasCommand.configTasks);
      }
      if (normalized.content?.trim()) {
        return normalized;
      }
      return {
        ...normalized,
        content:
          normalized.status === 'applied'
            ? '流程已生成并应用到画布。'
            : '流程已生成，可应用到画布。',
      };
    }
    return message;
  }

  function parseCommandPayload<T extends object>(
    payload: string | undefined,
    validator: (parsed: Record<string, unknown>) => boolean,
  ): T | undefined {
    if (!payload) {
      return undefined;
    }
    try {
      const parsed = JSON.parse(payload) as Record<string, unknown>;
      if (parsed && typeof parsed === 'object' && validator(parsed)) {
        return parsed as T;
      }
    } catch {
      return undefined;
    }
    return undefined;
  }

  function flowConfiguration(
    command: CanvasXmlCommand | undefined,
  ): FlowConfigurationPayload | undefined {
    if (!command) {
      return undefined;
    }
    const payload: FlowConfigurationPayload = {};
    if (Array.isArray(command.configTasks)) {
      payload.configTasks = command.configTasks;
    }
    if (command.flowValidationReport) {
      payload.flowValidationReport = command.flowValidationReport;
    }
    if (command.flowRepairPlan) {
      payload.flowRepairPlan = command.flowRepairPlan;
    }
    if (Array.isArray(command.nodeFormPatches)) {
      payload.nodeFormPatches = command.nodeFormPatches;
    }
    return Object.keys(payload).length > 0 ? payload : undefined;
  }

  function messageInteraction(payload: AiInteractionPayload | undefined) {
    if (!payload) {
      return undefined;
    }
    if (
      typeof payload.readOnly !== 'boolean' &&
      typeof payload.applicable !== 'boolean'
    ) {
      return undefined;
    }
    return {
      applicable: Boolean(payload.applicable),
      applyMode: typeof payload.applyMode === 'string' ? payload.applyMode : undefined,
      readOnly: Boolean(payload.readOnly),
    };
  }

  function parseOrchestrationContext(
    context: string | undefined,
  ): Record<string, unknown> | undefined {
    if (!context) return undefined;
    try {
      const parsed = JSON.parse(context);
      return parsed && typeof parsed === 'object'
        ? (parsed as Record<string, unknown>)
        : undefined;
    } catch {
      return undefined;
    }
  }

  return {
    acceptEvent,
    attachGlobalDraftToActiveShell,
    attachGlobalDraftToShell,
    appendNodeFormSuggestion,
    applyCanvasCommand,
    applyCanvasPatchCommand,
    activateShell,
    activeSession,
    activeNodeSession,
    activeShellId,
    activeOrchestration,
    focusedCanvasSession,
    nodeContext,
    latestFlowPlan,
    latestConfigTasks,
    latestGlobalPlanningContext,
    lineageStateForNode,
    requiredMissingPropertiesForNode,
    onFormSuggestion,
    onApplyFormSuggestion,
    canvasBinding,
    clearActive,
    deactivateCanvas,
    draft,
    history,
    interruptActive,
    isLoading,
    messages,
    pendingCanvasCommand,
    pendingCanvasPatchCommand,
    refreshHistory,
    registerCanvas,
    requireCanvasBinding,
    runFlowRepair,
    sendMessage,
    sendClarificationAnswer,
    applyFlowToCanvas,
    sendFieldSelection,
    sendTableSelection,
    setDraft,
    startNewFlowConversation,
    focusCurrentCanvasConversation,
    startNodeConversation,
    updateNodeConversationContext,
    setTransparencyLevel,
    startRequest,
    syncCanvasSavedVersion,
    transparencyLevel,
    unregisterCanvas,
  };
}
