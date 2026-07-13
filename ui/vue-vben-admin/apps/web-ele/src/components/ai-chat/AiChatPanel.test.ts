import { describe, expect, it } from 'vitest';

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

describe('AiChatPanel', () => {
  it('shows the clear conversation action for node-scoped sessions', () => {
    const source = readFileSync(resolve(__dirname, 'AiChatPanel.vue'), 'utf8');

    expect(source).toContain('const showClearConversationButton = computed');
    expect(source).toContain('isNodeConversationMode.value');
    expect(source).toContain("isNodeScope ? '清空当前节点对话' : '清空对话'");
    expect(source).toContain('v-if="showClearConversationButton"');
    expect(source).toContain('@click="clearActive"');
  });

  it('renders flow repair result cards from AI command payloads', () => {
    const source = readFileSync(resolve(__dirname, 'AiChatPanel.vue'), 'utf8');

    expect(source).toContain("import AiFlowRepairResultCard from './AiFlowRepairResultCard.vue'");
    expect(source).toContain('v-if="message.flowRepairResult"');
    expect(source).toContain(':payload="message.flowRepairResult"');
    expect(source).toContain('@confirm-node-form-patch="confirmNodeFormPatch"');
    expect(source).toContain('@apply-node-form-patch="applyNodeFormPatch"');
  });

  it('renders node form patch field-level diffs in repair result cards', () => {
    const source = readFileSync(resolve(__dirname, 'AiFlowRepairResultCard.vue'), 'utf8');

    expect(source).toContain('patchDiffRows');
    expect(source).toContain('formatPatchValue');
    expect(source).toContain('targetPath');
    expect(source).toContain('patch-diff-row');
    expect(source).toContain('字段变更');
  });

  it('wires repair result cards to open target node forms', () => {
    const panelSource = readFileSync(resolve(__dirname, 'AiChatPanel.vue'), 'utf8');
    const repairCardSource = readFileSync(
      resolve(__dirname, 'AiFlowRepairResultCard.vue'),
      'utf8',
    );

    expect(repairCardSource).toContain('openNodeForm: [nodeId: string]');
    expect(repairCardSource).toContain("emit('openNodeForm'");
    expect(panelSource).toContain('@open-node-form="openNodeForm"');
    expect(panelSource).toContain("new CustomEvent('ai-chat:open-node-form'");
  });

  it('supports partial acceptance of node form patch suggestions', () => {
    const repairCardSource = readFileSync(
      resolve(__dirname, 'AiFlowRepairResultCard.vue'),
      'utf8',
    );

    expect(repairCardSource).toContain('selectedSuggestionKeys');
    expect(repairCardSource).toContain('selectedSuggestions');
    expect(repairCardSource).toContain('toggleSuggestion');
    expect(repairCardSource).toContain('确认选中');
  });

  it('shows decision-level repair issues and actions', () => {
    const repairCardSource = readFileSync(
      resolve(__dirname, 'AiFlowRepairResultCard.vue'),
      'utf8',
    );

    expect(repairCardSource).toContain('visibleIssues');
    expect(repairCardSource).toContain('visibleActions');
    expect(repairCardSource).toContain('决策明细');
    expect(repairCardSource).toContain('后续动作');
  });

  it('lets the ETL canvas listen for AI node form open requests', () => {
    const canvasSource = readFileSync(
      resolve(__dirname, '../etl-designer/EtlCanvas.vue'),
      'utf8',
    );

    expect(canvasSource).toContain("'ai-chat:open-node-form'");
    expect(canvasSource).toContain('handleAiOpenNodeForm');
    expect(canvasSource).toContain('openEditDialog(cell)');
  });

  it('renders flow configuration cards from canvas XML command payloads', () => {
    const source = readFileSync(resolve(__dirname, 'AiChatPanel.vue'), 'utf8');

    expect(source).toContain("import AiFlowConfigurationCard from './AiFlowConfigurationCard.vue'");
    expect(source).toContain('v-if="message.flowConfiguration"');
    expect(source).toContain(':payload="message.flowConfiguration"');
    expect(source).toContain('@resolve-resource="resolveResourceAmbiguity"');
  });

  it('renders required readiness only for node-scoped conversations', () => {
    const panelSource = readFileSync(resolve(__dirname, 'AiChatPanel.vue'), 'utf8');
    const typesSource = readFileSync(resolve(__dirname, 'types.ts'), 'utf8');
    const configurationCardSource = readFileSync(
      resolve(__dirname, 'AiFlowConfigurationCard.vue'),
      'utf8',
    );

    expect(typesSource).toContain('export interface RequiredMissingPropertyPayload');
    expect(typesSource).toContain('requiredMissingProperties?: RequiredMissingPropertyPayload[]');
    expect(panelSource).toContain('requiredMissingProperties');
    expect(panelSource).toContain('nodeRequiredMissingProperties');
    expect(panelSource).toContain('待配置项');
    expect(panelSource).toContain('fieldDisplayName');
    expect(configurationCardSource).not.toContain('requiredMissingProperties');
    expect(configurationCardSource).not.toContain('待配置项');
  });
});
