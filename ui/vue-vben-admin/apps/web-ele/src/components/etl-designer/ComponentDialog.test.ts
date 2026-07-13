import { describe, expect, it } from 'vitest';

import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

describe('ComponentDialog', () => {
  it('uses Element Plus modal dialog with embedded AI panel height bounded by the dialog', () => {
    const source = readFileSync(
      resolve(__dirname, 'ComponentDialog.vue'),
      'utf8',
    );

    expect(source).toContain('ElDialog');
    expect(source).toContain(':close-on-click-modal="false"');
    expect(source).toContain(':close-on-press-escape="true"');
    expect(source).toContain('max-height: 80vh');
    expect(source).toContain('calc(80vh - 136px)');
    expect(source).not.toContain('etl-component-floating-panel');
  });

  it('checks AI configuration and shows a node-level prompt instead of silently swallowing form suggestion failures', () => {
    const source = readFileSync(
      resolve(__dirname, 'ComponentDialog.vue'),
      'utf8',
    );

    expect(source).toContain("import { fetchAiStatusApi } from '#/api/config'");
    expect(source).toContain('const aiConfigured = ref(true)');
    expect(source).toContain('管理员尚未配置 AI 模型 API 密钥，节点 AI 暂不可用');
    expect(source).toContain("ElMessage.error(errorMessage(error) || '节点 AI 建议生成失败')");
    expect(source).not.toContain("console.warn('AI form suggestion failed', error)");
  });

  it('activates node AI when the dialog opens and keeps node context fresh while collapsed', () => {
    const source = readFileSync(
      resolve(__dirname, 'ComponentDialog.vue'),
      'utf8',
    );

    expect(source).toContain('void activateNodeAiSessionSilently()');
    expect(source).toContain('sessionManager.startNodeConversation(context)');
    expect(source).toContain('sessionManager.updateNodeConversationContext(context)');
    expect(source).toContain('if (aiCollapsed.value) return;');
  });

  it('syncs final saved node form context after save succeeds', () => {
    const source = readFileSync(
      resolve(__dirname, 'ComponentDialog.vue'),
      'utf8',
    );

    expect(source).toContain('saveNodeFormContextApi');
    expect(source).toContain('async function syncSavedNodeContext');
    expect(source).toContain('void syncSavedNodeContext(result.mxCellProperties)');
    expect(source.indexOf('applyStepFormResultToCell(cell, model, result)'))
      .toBeLessThan(source.indexOf('void syncSavedNodeContext(result.mxCellProperties)'));
  });
});
