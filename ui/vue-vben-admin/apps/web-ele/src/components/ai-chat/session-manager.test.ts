import { ref } from 'vue';
import { describe, expect, it, vi } from 'vitest';

import { createAiSessionManager } from './session-manager';

describe('AI session manager', () => {
  it('interrupts A and restores isolated B state on route switch', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.setDraft('A草稿');
    manager.startRequest('req-a');

    await manager.activateShell(11);

    expect(api.interrupt).toHaveBeenCalledWith(
      1,
      expect.objectContaining({ requestId: 'req-a' }),
    );
    expect(manager.activeSession.value?.shellId).toBe(11);
    expect(manager.draft.value).toBe('');
  });

  it('drops late events whose request token is no longer active', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-a');
    await manager.activateShell(11);

    manager.acceptEvent(token, {
      payload: {
        messageId: 2,
        sessionId: 1,
        shellId: 10,
        xml: '<mxGraphModel/>',
      },
      type: 'canvas_xml',
    });

    expect(manager.pendingCanvasCommand.value).toBeNull();
  });

  it('does not restore historical canvas XML as pending work when returning to a shell', async () => {
    const api = createApi();
    api.getMessages.mockResolvedValueOnce([
      {
        commandPayload: JSON.stringify({
          baseShellVersion: 1,
          messageId: 9,
          sessionId: 1,
          shellId: 10,
          xml: '<mxGraphModel/>',
        }),
        commandType: 'canvas_xml',
        content: '已生成',
        extractedXml: '<mxGraphModel/>',
        id: 9,
        requestId: 'req-xml',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'completed',
      },
    ]);
    const manager = createAiSessionManager(api);

    await manager.activateShell(10);

    expect(manager.pendingCanvasCommand.value).toBeNull();
  });

  it('absorbs manual canvas saves by clearing stale AI commands for the same shell', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const version = ref(1);
    manager.registerCanvas({
      applyXml: vi.fn(),
      exportCompressedXml: () => '<compressed/>',
      instanceId: Symbol('canvas'),
      shellId: 10,
      version,
    });
    const token = manager.startRequest('req-1');
    manager.acceptEvent(token, {
      payload: {
        baseShellVersion: 1,
        messageId: 9,
        sessionId: 1,
        shellId: 10,
        xml: '<mxGraphModel/>',
      },
      type: 'canvas_xml',
    });

    manager.syncCanvasSavedVersion(10, 2);

    expect(version.value).toBe(2);
    expect(manager.pendingCanvasCommand.value).toBeNull();
  });

  it('shows a fallback text for applied canvas XML history messages', async () => {
    const api = createApi();
    api.getMessages.mockResolvedValueOnce([
      {
        commandPayload: JSON.stringify({
          messageId: 9,
          sessionId: 1,
          shellId: 10,
          xml: '<mxGraphModel/>',
        }),
        commandType: 'canvas_xml',
        content: '',
        extractedXml: '<mxGraphModel/>',
        id: 9,
        requestId: 'req-xml',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'applied',
      },
    ]);
    const manager = createAiSessionManager(api);

    await manager.activateShell(10);

    expect(manager.messages.value[0]).toMatchObject({
      content: '流程已生成并应用到画布。',
      extractedXml: '<mxGraphModel/>',
      status: 'applied',
    });
  });

  it('normalizes persisted canvas XML configuration payloads into messages', async () => {
    const api = createApi();
    api.getMessages.mockResolvedValueOnce([
      {
        commandPayload: JSON.stringify({
          configTasks: [
            {
              bindingState: {
                missingFacts: ['table'],
                status: 'blocked',
              },
              componentType: 'TableInputMeta',
              metadataState: { status: 'ready' },
              nodeId: 'read',
              nodeName: '读取订单',
            },
          ],
          flowRepairPlan: {
            actions: [{ actionType: 'resolve_resource_ambiguity', nodeId: 'read' }],
            blocked: true,
            summary: '需要确认读取表。',
          },
          flowValidationReport: {
            configuredCount: 0,
            issues: [{ code: 'missing_resource', nodeId: 'read' }],
            success: false,
            taskCount: 1,
          },
          messageId: 9,
          sessionId: 1,
          shellId: 10,
          xml: '<mxGraphModel/>',
        }),
        commandType: 'canvas_xml',
        content: '',
        extractedXml: '<mxGraphModel/>',
        id: 9,
        requestId: 'req-xml',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'completed',
      },
    ]);
    const manager = createAiSessionManager(api);

    await manager.activateShell(10);

    expect(manager.messages.value[0]).toMatchObject({
      flowConfiguration: {
        configTasks: [
          {
            nodeId: 'read',
          },
        ],
        flowRepairPlan: {
          blocked: true,
        },
        flowValidationReport: {
          success: false,
        },
      },
    });
  });

  it('still activates B when persisting A interruption fails', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.startRequest('req-a');
    api.interrupt.mockRejectedValueOnce(new Error('network down'));

    await manager.activateShell(11);

    expect(manager.activeSession.value?.shellId).toBe(11);
  });

  it('applies canvas XML and saves via API', async () => {
    const api = createApi();
    api.saveCanvas = vi.fn().mockResolvedValue({ version: 2 });
    api.markApplied = vi.fn().mockResolvedValue(undefined);
    const manager = createAiSessionManager(api);

    await manager.activateShell(10);
    manager.startRequest('req-1');

    manager.acceptEvent(
      { activation: 1, requestId: 'req-1', shellId: 10 },
      {
        payload: {
          messageId: 9,
          sessionId: 1,
          shellId: 10,
          xml: '<mxGraphModel/>',
        },
        type: 'canvas_xml',
      },
    );

    const applyXml = vi.fn();
    const version = ref(1);
    manager.registerCanvas({
      applyXml,
      exportCompressedXml: () => '<compressed/>',
      instanceId: Symbol('canvas'),
      shellId: 10,
      version,
    });

    await manager.applyCanvasCommand(manager.pendingCanvasCommand.value!);

    expect(applyXml).toHaveBeenCalledWith('<mxGraphModel/>');
    expect(api.saveCanvas).toHaveBeenCalledWith({
      content: '<compressed/>',
      id: 10,
      version: 1,
    });
    expect(api.markApplied).toHaveBeenCalledWith(1, 9);
    expect(version.value).toBe(2);
  });

  it('stores canvas XML configuration payloads from streaming events', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-flow');

    manager.acceptEvent(token, {
      payload: {
        configTasks: [
            {
            bindingState: { status: 'ready' },
            componentType: 'TableInputMeta',
            lineageState: {
              availableFields: [],
              outputFields: ['order_id', 'amount'],
            },
            metadataState: {
              requiredMissingProperties: [
                  {
                    displayName: 'SQL',
                    fieldName: 'sql',
                    formJsonPath: '$.sql',
                  },
                ],
                status: 'ready',
              },
              nodeId: 'read',
              nodeName: '读取订单',
            },
        ],
        flowRepairPlan: {
          actions: [],
          blocked: false,
          summary: '暂无阻塞动作。',
        },
        flowValidationReport: {
          configuredCount: 1,
          issues: [],
          success: true,
          taskCount: 1,
        },
        messageId: 99,
        sessionId: 1,
        shellId: 10,
        xml: '<mxGraphModel/>',
      },
      type: 'canvas_xml',
    });

    expect(manager.messages.value.at(-1)).toMatchObject({
      extractedXml: '<mxGraphModel/>',
      flowConfiguration: {
        configTasks: [
          {
            nodeId: 'read',
          },
        ],
        flowRepairPlan: {
          blocked: false,
        },
        flowValidationReport: {
          success: true,
        },
      },
    });
    expect(manager.requiredMissingPropertiesForNode('read')).toEqual([
      {
        displayName: 'SQL',
        fieldName: 'sql',
        formJsonPath: '$.sql',
      },
    ]);
    expect(manager.lineageStateForNode('read')).toEqual({
      availableFields: [],
      outputFields: ['order_id', 'amount'],
    });
  });

  it('stores clarification events on the streaming assistant message', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-clarify');

    manager.acceptEvent(token, {
      payload: {
        memoryType: 'synonym',
        options: [
          {
            description: '实际支付金额',
            label: '支付金额 pay_amount',
            metadata: { fieldMetadataId: 123, synonym: '订单金额' },
            value: 'field:123',
          },
        ],
        question: '订单金额应使用哪个字段？',
        questionId: 'q-1',
        reason: '存在 pay_amount 和 total_amount 两个候选字段。',
      },
      type: 'ask_clarification',
    });

    expect(manager.messages.value.at(-1)).toMatchObject({
      clarification: {
        memoryType: 'synonym',
        questionId: 'q-1',
      },
      content: '',
      role: 'assistant',
      status: 'streaming',
    });
  });

  it('stores canvas patch events for detached global canvas conversations', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.startNewFlowConversation();
    const token = manager.startRequest('req-patch');

    manager.acceptEvent(token, {
      payload: {
        applicable: true,
        applyMode: 'canvas_patch',
        messageId: 21,
        patches: [
          {
            afterNodeId: '3',
            componentType: 'DummyTransMeta',
            form: { name: '空操作' },
            nodeId: 'ai_new_1',
            op: 'append_node_after',
            title: '空操作',
          },
        ],
        readOnly: false,
        reason: '在过滤节点后追加空操作。',
        sessionId: 1,
        shellId: 10,
      },
      type: 'canvas_patch',
    });

    expect(manager.pendingCanvasPatchCommand.value).toMatchObject({
      messageId: 21,
      patches: [expect.objectContaining({ componentType: 'DummyTransMeta' })],
      shellId: 10,
    });
    expect(manager.messages.value.at(-1)).toMatchObject({
      canvasPatch: expect.objectContaining({ messageId: 21 }),
      id: 21,
      interaction: {
        applicable: true,
        applyMode: 'canvas_patch',
        readOnly: false,
      },
      requestId: 'req-patch',
      role: 'assistant',
    });
  });

  it('marks text-only tool messages as read-only when the event provides interaction metadata', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-explain');

    manager.acceptEvent(token, {
      payload: {
        applicable: false,
        applyMode: 'text',
        content: '当前流程已有画布内容。',
        readOnly: true,
      },
      type: 'text',
    });

    expect(manager.messages.value.at(-1)).toMatchObject({
      content: '当前流程已有画布内容。',
      interaction: {
        applicable: false,
        applyMode: 'text',
        readOnly: true,
      },
    });
  });

  it('stores orchestration progress for the active shell', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-stage');

    manager.acceptEvent(token, {
      payload: {
        context: { requestId: 'req-stage', stage: 'MATCH_TABLES' },
        sessionId: 1,
        shellId: 10,
        stage: 'MATCH_TABLES',
      },
      type: 'stage_progress',
    });

    expect(manager.activeOrchestration.value).toMatchObject({
      stage: 'MATCH_TABLES',
    });
    expect(manager.activeSession.value?.orchestrationStage).toBe(
      'MATCH_TABLES',
    );
  });

  it('sends orchestration state with the next canvas request', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-stage');
    manager.acceptEvent(token, {
      payload: {
        context: { selectedTable: 'bill_detail' },
        sessionId: 1,
        shellId: 10,
        stage: 'CONFIRM_TABLES',
      },
      type: 'stage_progress',
    });

    await manager.sendMessage('选择 bill_detail', 3);

    expect(api.stream).toHaveBeenCalledWith(
      expect.objectContaining({
        message: '选择 bill_detail',
        orchestrationContext: expect.objectContaining({
          originalUserMessage: '选择 bill_detail',
          selectedTable: 'bill_detail',
        }),
        orchestrationStage: 'CONFIRM_TABLES',
        shellId: 10,
        shellVersion: 3,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('starts a new flow conversation without current canvas context', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.registerCanvas({
      applyXml: vi.fn(),
      exportCompressedXml: () => '<compressed/>',
      instanceId: Symbol('canvas'),
      shellId: 10,
      version: ref(5),
    });

    manager.startNewFlowConversation();
    await manager.sendMessage('新开一个账单月报流程', {
      projectId: 3,
    });

    expect(manager.activeSession.value).toBeNull();
    expect(manager.focusedCanvasSession.value).toBeNull();
    expect(api.stream).toHaveBeenCalledWith(
      expect.not.objectContaining({
        canvasSnapshot: expect.anything(),
        sessionId: expect.anything(),
        shellId: expect.anything(),
        shellVersion: expect.anything(),
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
    expect(api.stream).toHaveBeenCalledWith(
      expect.objectContaining({
        message: '新开一个账单月报流程',
        projectId: 3,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('returns to the shell session after creating a shell from a new flow', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);

    manager.startNewFlowConversation();
    await manager.activateShell(10);
    manager.focusCurrentCanvasConversation();
    await manager.sendMessage('继续生成流程', 0);

    expect(manager.activeSession.value?.shellId).toBe(10);
    expect(api.stream).toHaveBeenLastCalledWith(
      expect.objectContaining({
        message: '继续生成流程',
        sessionId: 1,
        shellId: 10,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('carries new-flow context into the created shell conversation locally', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);

    manager.startNewFlowConversation();
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        components: [
          {
            componentType: 'TableInputMeta',
            name: '读取成本数据',
          },
        ],
        reason: '同步成本数据到费用数据',
      },
      type: 'flow_plan',
    });

    await manager.activateShell(10);
    manager.focusCurrentCanvasConversation();
    manager.attachGlobalDraftToActiveShell();

    expect(api.stream).not.toHaveBeenCalled();
    expect(manager.messages.value).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          flowPlan: expect.objectContaining({
            reason: '同步成本数据到费用数据',
          }),
          sessionId: 1,
        }),
      ]),
    );
    expect(manager.latestGlobalPlanningContext.value.flowPlan).toMatchObject({
      reason: '同步成本数据到费用数据',
    });
  });

  it('sends the latest planning context with regular global messages', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        components: [
          {
            componentType: 'FilterRowsMeta',
            id: 'filter',
            name: '过滤NXIN公司5月份数据',
          },
        ],
        reason: '读取接口调用记录后过滤并汇总月报',
      },
      type: 'flow_plan',
    });

    await manager.sendMessage('确认', 6);

    expect(api.stream).toHaveBeenLastCalledWith(
      expect.objectContaining({
        message: '确认',
        orchestrationContext: expect.objectContaining({
          flowPlan: expect.objectContaining({
            reason: '读取接口调用记录后过滤并汇总月报',
          }),
        }),
        sessionId: 1,
        shellId: 10,
        shellVersion: 6,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('applies a flow plan by sending it back and auto-rendering returned canvas XML', async () => {
    const api = createApi();
    api.saveCanvas.mockResolvedValue({ version: 8 });
    api.markApplied.mockResolvedValue(undefined);
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const applyXml = vi.fn();
    const version = ref(7);
    manager.registerCanvas({
      applyXml,
      exportCompressedXml: () => '<compressed-after-ai/>',
      instanceId: Symbol('canvas'),
      shellId: 10,
      version,
    });
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        components: [
          {
            componentType: 'TableInputMeta',
            id: 'read_source',
            name: '读取源数据',
          },
        ],
        edges: [],
        reason: '读取源数据并输出',
      },
      type: 'flow_plan',
    });
    api.stream.mockImplementationOnce(async (request, _signal, onEvent) => {
      expect(request).toMatchObject({
        message: '__APPLY_FLOW_TO_CANVAS__',
        orchestrationContext: {
          deferComponentConfigToNodeDialog: true,
          flowPlan: expect.objectContaining({
            reason: '读取源数据并输出',
          }),
        },
        orchestrationStage: 'PLAN_FLOW',
        sessionId: 1,
        shellId: 10,
        shellVersion: 7,
        systemAction: true,
      });
      onEvent({
        payload: {
          baseShellVersion: 7,
          messageId: 99,
          sessionId: 1,
          shellId: 10,
          xml: '<mxGraphModel/>',
        },
        type: 'canvas_xml',
      });
      onEvent({ payload: {}, type: 'done' });
    });

    await manager.applyFlowToCanvas(
      { __applyFlowToCanvas: { enabled: true } },
      { orchestrationStage: 'PLAN_FLOW', shellVersion: 7 },
    );

    expect(applyXml).toHaveBeenCalledWith('<mxGraphModel/>');
    expect(api.saveCanvas).toHaveBeenCalledWith({
      content: '<compressed-after-ai/>',
      id: 10,
      version: 7,
    });
    expect(api.markApplied).toHaveBeenCalledWith(1, 99);
    expect(version.value).toBe(8);
  });

  it('auto-applies pending canvas XML once the canvas becomes ready', async () => {
    const api = createApi();
    api.saveCanvas.mockResolvedValue({ version: 8 });
    api.markApplied.mockResolvedValue(undefined);
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const applyXml = vi.fn();
    const isReady = ref(false);
    const version = ref(7);
    manager.registerCanvas({
      applyXml,
      exportCompressedXml: () => '<compressed-after-ai/>',
      instanceId: Symbol('canvas'),
      isReady,
      shellId: 10,
      version,
    });
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        baseShellVersion: 7,
        messageId: 99,
        sessionId: 1,
        shellId: 10,
        xml: '<mxGraphModel/>',
      },
      type: 'canvas_xml',
    });

    await manager.applyCanvasCommand(manager.pendingCanvasCommand.value!).catch(() => undefined);
    expect(applyXml).not.toHaveBeenCalled();
    expect(manager.pendingCanvasCommand.value).toMatchObject({
      messageId: 99,
      shellId: 10,
    });

    isReady.value = true;

    await vi.waitFor(() => {
      expect(applyXml).toHaveBeenCalledWith('<mxGraphModel/>');
      expect(api.saveCanvas).toHaveBeenCalledWith({
        content: '<compressed-after-ai/>',
        id: 10,
        version: 7,
      });
      expect(api.markApplied).toHaveBeenCalledWith(1, 99);
      expect(manager.pendingCanvasCommand.value).toBeNull();
    });
  });

  it('sends the latest planning context with node-scoped messages', async () => {
    const api = {
      ...createApi(),
      getOrCreateNode: vi.fn().mockResolvedValue({
        componentKey: 'filter',
        componentType: 'FilterRowsMeta',
        currentRound: 1,
        id: 11,
        projectId: 3,
        shellCategory: 'transform',
        shellId: 10,
        title: '过滤NXIN公司5月份数据',
      }),
    };
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        components: [
          {
            componentType: 'FilterRowsMeta',
            id: 'filter',
            name: '过滤NXIN公司5月份数据',
          },
        ],
        reason: '读取接口调用记录后过滤并汇总月报',
      },
      type: 'flow_plan',
    });
    manager.latestGlobalPlanningContext.value = {
      ...manager.latestGlobalPlanningContext.value,
      originalUserMessage: '请帮我把NXIN这家公司5月份的费用明细找出来',
    };
    await manager.startNodeConversation({
      componentType: 'FilterRowsMeta',
      form: { name: '过滤NXIN公司5月份数据' },
      nodeId: 'filter',
      title: '过滤NXIN公司5月份数据',
    });

    await manager.sendMessage('正常就发送到选择费用相关字段', {
      shellVersion: 6,
    });

    expect(api.stream).toHaveBeenLastCalledWith(
      expect.objectContaining({
        message: '正常就发送到选择费用相关字段',
        orchestrationContext: expect.objectContaining({
          flowPlan: expect.objectContaining({
            reason: '读取接口调用记录后过滤并汇总月报',
          }),
          nodeChatContext: expect.objectContaining({
            componentType: 'FilterRowsMeta',
            nodeId: 'filter',
          }),
          nodeScopedConversation: true,
          originalUserMessage: '请帮我把NXIN这家公司5月份的费用明细找出来',
        }),
        sessionId: 11,
        shellId: 10,
        shellVersion: 6,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('clears the active node-scoped conversation', async () => {
    const api = {
      ...createApi(),
      clear: vi.fn().mockResolvedValue({
        componentKey: 'table-input',
        componentType: 'TableInputMeta',
        currentRound: 2,
        id: 11,
        projectId: 3,
        shellCategory: 'transform' as const,
        shellId: 10,
        title: '读取接口调用记录',
      }),
      getMessages: vi.fn().mockResolvedValue([
        {
          content: '节点历史消息',
          id: 21,
          requestId: 'req-node-history',
          role: 'assistant' as const,
          roundNo: 1,
          sessionId: 11,
          status: 'completed' as const,
        },
      ]),
      getOrCreateNode: vi.fn().mockResolvedValue({
        componentKey: 'table-input',
        componentType: 'TableInputMeta',
        currentRound: 1,
        id: 11,
        projectId: 3,
        shellCategory: 'transform' as const,
        shellId: 10,
        title: '读取接口调用记录',
      }),
    };
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    await manager.startNodeConversation({
      componentType: 'TableInputMeta',
      form: { datasource: 8, name: '读取接口调用记录' },
      nodeId: 'table-input',
      title: '读取接口调用记录',
    });
    manager.setDraft('节点草稿');

    await manager.clearActive();

    expect(api.clear).toHaveBeenCalledWith(11);
    expect(manager.messages.value).toEqual([]);
    expect(manager.draft.value).toBe('');
    expect(manager.isLoading.value).toBe(false);
  });

  it('keeps carried new-flow messages visible after activating the created shell', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);

    manager.startNewFlowConversation();
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        components: [
          {
            componentType: 'TableInputMeta',
            name: '读取成本数据',
          },
        ],
        reason: '同步成本数据到费用数据',
      },
      type: 'flow_plan',
    });

    await manager.activateShell(10);
    manager.attachGlobalDraftToShell(10);

    expect(manager.messages.value).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          flowPlan: expect.objectContaining({
            reason: '同步成本数据到费用数据',
          }),
          sessionId: 1,
        }),
        expect.objectContaining({
          componentConfigRequirements: expect.objectContaining({
            reason: '流程已规划，具体数据源、表、字段和规则将在对应节点中逐步确认。',
          }),
          sessionId: 1,
        }),
      ]),
    );
  });

  it('does not wipe carried messages when the route watcher reloads the created shell', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);

    manager.startNewFlowConversation();
    const token = manager.startRequest('req-flow');
    manager.acceptEvent(token, {
      payload: {
        components: [
          {
            componentType: 'TableInputMeta',
            name: '读取成本数据',
          },
        ],
        reason: '同步成本数据到费用数据',
      },
      type: 'flow_plan',
    });

    await manager.activateShell(10);
    manager.attachGlobalDraftToShell(10);
    await manager.activateShell(10, { forceReload: true });

    expect(manager.messages.value).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          flowPlan: expect.objectContaining({
            reason: '同步成本数据到费用数据',
          }),
        }),
        expect.objectContaining({
          componentConfigRequirements: expect.any(Object),
        }),
      ]),
    );
  });

  it('reloads persisted messages when the current shell cache was empty', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);

    api.getMessages.mockResolvedValueOnce([]);
    await manager.activateShell(10);

    api.getMessages.mockResolvedValueOnce([
      {
        content: '历史回答',
        id: 12,
        requestId: 'req-history',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'completed',
      },
    ]);
    await manager.activateShell(10, { forceReload: true });

    expect(manager.messages.value).toEqual([
      expect.objectContaining({
        content: '历史回答',
        requestId: 'req-history',
      }),
    ]);
  });

  it('starts a node-scoped conversation with current canvas and node context', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.registerCanvas({
      applyXml: vi.fn(),
      exportCompressedXml: () => '<compressed/>',
      instanceId: Symbol('canvas'),
      shellId: 10,
      version: ref(6),
    });

    manager.startNodeConversation({
      componentType: 'TableInputMeta',
      form: { name: '读取订单', sql: 'select * from orders' },
      nodeId: 'node-1',
      title: '读取订单',
    });
    await manager.sendMessage('重新帮我看这个节点', {
      projectId: 3,
      shellVersion: 6,
    });

    expect(manager.activeSession.value).toBeNull();
    expect(manager.focusedCanvasSession.value?.shellId).toBe(10);
    expect(api.stream).toHaveBeenCalledWith(
      expect.objectContaining({
        canvasSnapshot: '<compressed/>',
        message: '重新帮我看这个节点',
        orchestrationContext: {
          nodeChatContext: {
            componentType: 'TableInputMeta',
            form: { name: '读取订单', sql: 'select * from orders' },
            nodeId: 'node-1',
            title: '读取订单',
          },
          nodeScopedConversation: true,
        },
        projectId: 3,
        sessionId: 1,
        shellId: 10,
        shellVersion: 6,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('accepts node-scoped SSE events for persisted node sessions', async () => {
    const api = createApi();
    api.stream.mockImplementationOnce(async (_request, _signal, onEvent) => {
      onEvent({
        payload: {
          applicable: true,
          applyMode: 'node_form_suggestion',
          confidence: 0.98,
          explanation: '已生成当前表输入节点 SQL 建议',
          hasMetadata: true,
          readOnly: false,
          suggestions: [
            {
              confidence: 0.98,
              explanation: '根据元数据生成 SQL',
              targetPath: '$.sql',
              title: '查询 cost 字段',
              value: 'SELECT cost\nFROM exchange_api_observation_log',
            },
          ],
        },
        type: 'node_form_suggestion',
      });
      onEvent({ payload: {}, type: 'done' });
    });
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.startNodeConversation({
      componentType: 'TableInputMeta',
      form: { datasource: 8, name: '读取接口调用记录' },
      nodeId: 'node-1',
      title: '读取接口调用记录',
    });

    await manager.sendMessage('调用记录是在exchange_api_observation_log这张表，应该从这里查询cost', {
      shellVersion: 7,
    });

    expect(manager.isLoading.value).toBe(false);
    expect(manager.messages.value.at(-1)).toMatchObject({
      formSuggestion: {
        explanation: '已生成当前表输入节点 SQL 建议',
        suggestions: [
          expect.objectContaining({
            targetPath: '$.sql',
            value: 'SELECT cost\nFROM exchange_api_observation_log',
          }),
        ],
      },
      interaction: {
        applicable: true,
        applyMode: 'node_form_suggestion',
        readOnly: false,
      },
      role: 'assistant',
      status: 'completed',
    });
  });

  it('returns to current shell history after clearing node context', async () => {
    const api = createApi();
    api.getMessages.mockResolvedValueOnce([
      {
        content: '历史全局会话',
        id: 30,
        requestId: 'req-history',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'completed',
      },
    ]);
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.startNodeConversation({
      componentType: 'TableInputMeta',
      form: { datasource: 8, name: '读取接口调用记录' },
      nodeId: 'node-1',
      title: '读取接口调用记录',
    });

    expect(manager.activeSession.value).toBeNull();
    manager.updateNodeConversationContext(null);

    expect(manager.activeSession.value?.shellId).toBe(10);
    expect(manager.messages.value.at(-1)).toMatchObject({
      content: '历史全局会话',
      role: 'assistant',
      status: 'completed',
    });
  });

  it('stores component configuration requirements in global new-flow conversations', () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    manager.startNewFlowConversation();
    const token = manager.startRequest('req-config-global');

    manager.acceptEvent(token, {
      payload: {
        componentTypes: ['TableInputMeta', 'TableOutputMeta'],
        popupRequirements: [
          {
            componentName: '表输入',
            componentType: 'TableInputMeta',
            displayName: '数据源',
            fieldName: 'datasource',
            formJsonPath: '$.datasource',
            mode: 'popup',
            optionsSource: 'datasource',
            refType: 'datasource',
          },
        ],
        reason: '部分组件存在必须确认的资源或数据流配置，请先补充后再生成画布。',
      },
      type: 'component_config_requirements',
    });

    expect(manager.messages.value.at(-1)).toMatchObject({
      componentConfigRequirements: {
        componentTypes: ['TableInputMeta', 'TableOutputMeta'],
        popupRequirements: [
          {
            componentType: 'TableInputMeta',
            fieldName: 'datasource',
          },
        ],
      },
      content: '部分组件存在必须确认的资源或数据流配置，请先补充后再生成画布。',
      role: 'assistant',
      status: 'streaming',
    });
  });

  it('stores component configuration requirements in node conversations', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.startNodeConversation({
      componentType: 'TableInputMeta',
      form: { name: '读取费用明细' },
      nodeId: 'node-1',
      title: '读取费用明细',
    });
    const token = manager.startRequest('req-config-node');

    manager.acceptEvent(token, {
      payload: {
        componentTypes: ['TableInputMeta'],
        popupRequirements: [
          {
            componentName: '表输入',
            componentType: 'TableInputMeta',
            displayName: '数据源',
            fieldName: 'datasource',
            formJsonPath: '$.datasource',
            mode: 'popup',
            optionsSource: 'datasource',
            refType: 'datasource',
          },
        ],
        reason: '当前节点需要确认数据源。',
      },
      type: 'component_config_requirements',
    });

    expect(manager.messages.value.at(-1)).toMatchObject({
      componentConfigRequirements: {
        componentTypes: ['TableInputMeta'],
      },
      content: '当前节点需要确认数据源。',
      role: 'assistant',
      status: 'streaming',
    });
  });

  it('sends clarification answers with transparency mode and canvas context', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const version = ref(7);
    manager.registerCanvas({
      applyXml: vi.fn(),
      exportCompressedXml: () => '<compressed/>',
      instanceId: Symbol('canvas'),
      shellId: 10,
      version,
    });
    manager.setTransparencyLevel('detailed');

    await manager.sendClarificationAnswer(
      {
        memoryType: 'synonym',
        options: [
          {
            label: '支付金额 pay_amount',
            metadata: { fieldMetadataId: 123, synonym: '订单金额' },
            value: 'field:123',
          },
        ],
        question: '订单金额应使用哪个字段？',
        questionId: 'q-1',
      },
      {
        label: '支付金额 pay_amount',
        metadata: { fieldMetadataId: 123, synonym: '订单金额' },
        value: 'field:123',
      },
      { datasourceId: 42, shellVersion: 7 },
    );

    expect(api.stream).toHaveBeenCalledWith(
      expect.objectContaining({
        canvasSnapshot: '<compressed/>',
        clarificationAnswer: {
          metadata: { fieldMetadataId: 123, synonym: '订单金额' },
          memoryType: 'synonym',
          question: '订单金额应使用哪个字段？',
          questionId: 'q-1',
          selectedLabel: '支付金额 pay_amount',
          selectedValue: 'field:123',
        },
        datasourceId: 42,
        message: '支付金额 pay_amount',
        shellId: 10,
        shellVersion: 7,
        transparencyLevel: 'detailed',
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('exports the active canvas snapshot at every AI request instead of reusing an old snapshot', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const exportCompressedXml = vi.fn()
      .mockReturnValueOnce('<compressed-before-save-v1/>')
      .mockReturnValueOnce('<compressed-before-save-v2/>');
    manager.registerCanvas({
      applyXml: vi.fn(),
      exportCompressedXml,
      instanceId: Symbol('canvas'),
      shellId: 10,
      version: ref(7),
    });

    await manager.sendMessage('第一次修改当前流程', 7);
    await manager.sendMessage('第二次继续修改当前流程', 7);

    expect(exportCompressedXml).toHaveBeenCalledTimes(2);
    expect(api.stream).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({
        canvasSnapshot: '<compressed-before-save-v1/>',
        message: '第一次修改当前流程',
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
    expect(api.stream).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({
        canvasSnapshot: '<compressed-before-save-v2/>',
        message: '第二次继续修改当前流程',
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });

  it('normalizes persisted clarification command payloads into messages', async () => {
    const api = createApi();
    api.getMessages.mockResolvedValueOnce([
      {
        commandPayload: JSON.stringify({
          memoryType: 'enum_mapping',
          options: [{ label: '3 - 已取消', value: '3' }],
          question: '请选择取消状态值',
        }),
        commandType: 'ask_clarification',
        content: '',
        id: 12,
        requestId: 'req-old',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'completed',
      },
    ]);
    const manager = createAiSessionManager(api);

    await manager.activateShell(10);

    expect(manager.messages.value[0]?.clarification).toMatchObject({
      memoryType: 'enum_mapping',
      question: '请选择取消状态值',
    });
  });

  it('stores flow repair results from streaming events', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    const token = manager.startRequest('req-repair');

    manager.acceptEvent(token, {
      payload: {
        executionResults: [
          {
            actionType: 'resolve_resource_ambiguity',
            nodeId: 'read',
            status: 'resolved',
          },
        ],
        finalReport: {
          configuredCount: 1,
          issues: [],
          success: true,
          taskCount: 1,
        },
        nodeFormPatches: [
          {
            actionType: 'confirm_node_form_patch',
            componentType: 'TableInputMeta',
            nodeId: 'read',
            requiresConfirmation: true,
            suggestions: [{ targetPath: '$.sql', title: 'SQL', value: 'SELECT 1' }],
          },
        ],
        postRepairPlan: {
          actions: [],
          blocked: false,
          summary: '修复后无阻塞动作。',
        },
        updatedTasks: [
          {
            bindingState: { complete: true, status: 'ready' },
            componentType: 'TableInputMeta',
            metadataState: {
              requiredMissingProperties: [
                {
                  displayName: 'SQL',
                  fieldName: 'sql',
                  formJsonPath: '$.sql',
                },
              ],
            },
            nodeId: 'read',
            nodeName: '读取订单',
          },
        ],
      },
      type: 'flow_repair_result',
    });

    expect(manager.messages.value.at(-1)).toMatchObject({
      content: '流程修复已执行。',
      flowRepairResult: {
        finalReport: {
          success: true,
          taskCount: 1,
        },
        nodeFormPatches: [
          {
            nodeId: 'read',
            requiresConfirmation: true,
          },
        ],
        postRepairPlan: {
          blocked: false,
        },
        updatedTasks: [
          {
            nodeId: 'read',
          },
        ],
      },
      role: 'assistant',
      status: 'streaming',
    });
    expect(manager.requiredMissingPropertiesForNode('read')).toEqual([
      {
        displayName: 'SQL',
        fieldName: 'sql',
        formJsonPath: '$.sql',
      },
    ]);
  });

  it('normalizes persisted flow repair result command payloads into messages', async () => {
    const api = createApi();
    api.getMessages.mockResolvedValueOnce([
      {
        commandPayload: JSON.stringify({
          finalReport: {
            configuredCount: 0,
            issues: [{ code: 'missing_resource', nodeId: 'read' }],
            success: false,
            taskCount: 1,
          },
          postRepairPlan: {
            actions: [{ actionType: 'confirm_resource', nodeId: 'read' }],
            blocked: true,
            summary: '仍需确认资源。',
          },
          updatedTasks: [{ componentType: 'TableInputMeta', nodeId: 'read' }],
        }),
        commandType: 'flow_repair_result',
        content: '',
        id: 22,
        requestId: 'req-repair-old',
        role: 'assistant',
        roundNo: 1,
        sessionId: 1,
        status: 'completed',
      },
    ]);
    const manager = createAiSessionManager(api);

    await manager.activateShell(10);

    expect(manager.messages.value[0]).toMatchObject({
      content: '流程修复结果已返回。',
      flowRepairResult: {
        finalReport: {
          success: false,
        },
        postRepairPlan: {
          blocked: true,
        },
      },
    });
  });

  it('sends confirmed flow repair actions through a system repair request', async () => {
    const api = createApi();
    const manager = createAiSessionManager(api);
    await manager.activateShell(10);
    manager.acceptEvent(manager.startRequest('req-plan'), {
      payload: {
        components: [{ componentType: 'TableInputMeta', id: 'read' }],
      },
      type: 'flow_plan',
    });

    await manager.runFlowRepair([
      {
        actionType: 'resolve_resource_ambiguity',
        componentType: 'TableInputMeta',
        nodeId: 'read',
        payload: {
          selectedRuntimeFacts: {
            sourceEntityKey: 'employee_latest',
          },
        },
      },
    ]);

    expect(api.stream).toHaveBeenCalledWith(
      expect.objectContaining({
        message: '__RUN_FLOW_REPAIR__',
        repairActions: [
          expect.objectContaining({
            actionType: 'resolve_resource_ambiguity',
            nodeId: 'read',
            payload: {
              selectedRuntimeFacts: {
                sourceEntityKey: 'employee_latest',
              },
            },
          }),
        ],
        systemAction: true,
      }),
      expect.any(AbortSignal),
      expect.any(Function),
    );
  });
});

function createApi() {
  return {
    clear: vi.fn(),
    getHistory: vi.fn().mockResolvedValue([]),
    getMessages: vi.fn().mockResolvedValue([]),
    getOrCreate: vi.fn((shellId: number) =>
      Promise.resolve({
        currentRound: 1,
        id: shellId === 10 ? 1 : 2,
        projectId: 3,
        shellCategory: 'transform' as const,
        shellId,
        title: `脚本${shellId}`,
      }),
    ),
    interrupt: vi.fn().mockResolvedValue(undefined),
    markApplied: vi.fn(),
    saveCanvas: vi.fn(),
    stream: vi.fn(),
  };
}
