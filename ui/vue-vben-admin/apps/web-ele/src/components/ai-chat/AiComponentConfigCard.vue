<script lang="ts" setup>
import type {
  ComponentConfigRequirement,
  ComponentConfigRequirementsPayload,
} from './types';

import { computed } from 'vue';

import { ElButton } from 'element-plus';

defineOptions({ name: 'AiComponentConfigCard' });

const props = defineProps<{
  disabled?: boolean;
  payload: ComponentConfigRequirementsPayload;
  projectId?: number;
}>();

const emit = defineEmits<{
  submit: [answers: Record<string, Record<string, unknown>>];
}>();

const pendingNodes = computed(() => buildPendingNodes());

function componentKey(item: ComponentConfigRequirement) {
  return (
    item.componentKey ||
    item.componentInstanceId ||
    item.componentType ||
    'unknown'
  );
}

function resourceKind(item: ComponentConfigRequirement) {
  return String(item.refType || item.fieldType || '').trim().toLowerCase();
}

function buildPendingNodes() {
  const nodeMap = new Map<
    string,
    { hints: Set<string>; name: string; purpose?: string }
  >();

  for (const component of props.payload.components ?? []) {
    const key = String(component.id || component.componentType || '');
    if (!key) continue;
    nodeMap.set(key, {
      hints: new Set(),
      name:
        component.name ||
        component.componentName ||
        component.purpose ||
        component.componentType,
      purpose: component.purpose,
    });
  }

  for (const item of props.payload.popupRequirements ?? []) {
    const key = componentKey(item);
    const node = nodeMap.get(key) ?? {
      hints: new Set<string>(),
      name: item.componentName || item.componentType || '待配置节点',
    };
    node.hints.add(requirementHint(item));
    nodeMap.set(key, node);
  }

  if (nodeMap.size === 0) {
    for (const componentType of props.payload.componentTypes ?? []) {
      nodeMap.set(componentType, {
        hints: new Set(['进入节点后完成必要配置']),
        name: componentType,
      });
    }
  }

  return [...nodeMap.values()].map((node) => ({
    ...node,
    hints: [...node.hints],
  }));
}

function requirementHint(item: ComponentConfigRequirement) {
  const kind = resourceKind(item);
  if (kind === 'datasource') return '进入节点后确认数据源';
  if (kind === 'table') return '进入节点后确认数据表';
  if (kind === 'field') return '进入节点后确认字段';
  if (['ftp', 'sftp'].includes(kind)) return '进入节点后确认文件连接';
  if (['path', 'file', 'directory'].includes(kind)) {
    return '进入节点后确认文件位置';
  }
  return '进入节点后完成必要配置';
}

function submit() {
  emit('submit', {
    __applyFlowToCanvas: {
      enabled: true,
    },
  });
}
</script>

<template>
  <div class="ai-config-card">
    <div class="text-foreground text-sm font-medium">待配置节点</div>
    <div class="text-muted-foreground mt-1 text-xs">
      流程已规划，具体数据源、表、字段和规则将在对应节点中逐步确认。
    </div>

    <div v-if="pendingNodes.length" class="mt-3 space-y-2">
      <div
        v-for="node in pendingNodes"
        :key="node.name"
        class="pending-node"
      >
        <div class="truncate text-xs font-medium">{{ node.name }}</div>
        <div class="text-muted-foreground mt-1 text-xs">
          {{ node.hints.length ? node.hints.join('，') : '进入节点后完成必要配置' }}
        </div>
      </div>
    </div>

    <ElButton
      :disabled="disabled"
      class="mt-3 w-full"
      size="small"
      type="primary"
      @click="submit"
    >
      应用到流程
    </ElButton>
  </div>
</template>

<style scoped>
.ai-config-card {
  max-width: 85%;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--background));
}

.pending-node {
  padding: 8px;
  border: 1px solid hsl(var(--border));
  border-radius: 6px;
  background: hsl(var(--muted));
}
</style>
