<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, reactive, ref, toRef, watch } from 'vue';

import {
  ElButton,
  ElDialog,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTree,
} from 'element-plus';

import {
  useFormHydration,
  useKettleOptions,
  useSourceFields,
} from '../../composables';

/** 条件树节点 */
interface ConditionNode {
  children: ConditionNode[];
  config?: ConditionConfig;
  expandable?: boolean;
  header?: string;
  id: number;
  label: string;
}

/** 条件配置 */
interface ConditionConfig {
  accuracy: number;
  category: string;
  format: string;
  function: string;
  leftValuename: string;
  lengthValue: number;
  negate: string;
  rightValuename: string;
  value: string;
}

interface Props {
  formData?: Record<string, any>;
  nextSteps?: StepNode[];
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

function defaultFilterRowsConditions(): ConditionNode[] {
  return [
    {
      id: 0,
      label: '条件列',
      header: 'root',
      expandable: true,
      children: [],
    },
  ];
}

const form = useFormHydration(
  {
    name: '',
    initFlag: true,
    fieldMappingData: [] as any[],
    sendTrueTo: '',
    sendFalseTo: '',
    conditions: defaultFilterRowsConditions(),
  },
  toRef(props, 'formData'),
  {
    onHydrated: normalizeConditions,
  },
);

function normalizeConditions() {
  if (!Array.isArray(form.conditions) || form.conditions.length === 0) {
    form.conditions = defaultFilterRowsConditions();
    return;
  }
  const root = form.conditions[0];
  if (!root) {
    form.conditions = defaultFilterRowsConditions();
    return;
  }
  const usedIds = new Set<number>();
  let nextId = Date.now();
  const allocateId = () => {
    while (usedIds.has(nextId)) nextId++;
    usedIds.add(nextId);
    return nextId++;
  };
  normalizeNode(root, 0, true, usedIds, allocateId);
}

function normalizeNode(
  node: ConditionNode,
  fallbackId?: number,
  root = false,
  usedIds = new Set<number>(),
  allocateId = () => Date.now(),
) {
  const candidateId = Number(node.id);
  if (Number.isFinite(candidateId) && !usedIds.has(candidateId)) {
    node.id = candidateId;
    usedIds.add(node.id);
  } else if (
    fallbackId !== undefined &&
    Number.isFinite(fallbackId) &&
    !usedIds.has(fallbackId)
  ) {
    node.id = fallbackId;
    usedIds.add(node.id);
  } else {
    node.id = allocateId();
  }
  node.label =
    node.label || node.config?.leftValuename || (root ? '条件列' : '条件');
  node.header = root ? 'root' : (node.header || 'node');
  node.expandable = node.expandable ?? true;
  const children = Array.isArray(node.children) ? node.children : [];
  node.children = children;
  node.children.forEach((child) =>
    normalizeNode(child, undefined, false, usedIds, allocateId),
  );
}

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');
const { values: functions } = useKettleOptions('condition.functions');
const { values: dateFormats } = useKettleOptions('conversion.date-formats');
const { values: numberFormats } = useKettleOptions('conversion.number-formats');
const negates = ['Y', 'N'];

/** 下游步骤选项 */
const nextStepOptions = computed(() => {
  const steps = props.nextSteps;
  if (!steps || steps.length === 0) return [];
  return steps.map((step) => ({
    label: step.title,
    value: step.value ?? step.title,
  }));
});

// ─── ElTree ref ──────────────────────────────────────────────────────────────

const treeRef = ref<any>(null);

// ─── 条件对话框 ──────────────────────────────────────────────────────────────

const conditionDialogVisible = ref(false);
const conditionDialogAction = ref<'add' | 'modify'>('add');
let selectNodeRef: any = null;

const conditionDialog = reactive<ConditionConfig>({
  negate: 'N',
  leftValuename: '',
  function: '',
  rightValuename: '',
  value: '',
  category: 'String',
  lengthValue: -1,
  accuracy: -1,
  format: '',
});

/** 当前选中类型对应的格式选项 */
const currentFormats = computed(() => {
  if (conditionDialog.category === 'Date') {
    return dateFormats.value;
  }
  if (['BigNumber', 'Integer', 'Number'].includes(conditionDialog.category)) {
    return numberFormats.value;
  }
  return [];
});

// 右字段与值互斥：选择右字段时清空值并禁用，选择值时清空右字段并禁用
watch(
  () => conditionDialog.rightValuename,
  (val) => {
    if (val) {
      conditionDialog.value = '';
    }
  },
);

watch(
  () => conditionDialog.value,
  (val) => {
    if (val) {
      conditionDialog.rightValuename = '';
    }
  },
);

function resetConditionDialog() {
  conditionDialog.negate = 'N';
  conditionDialog.leftValuename = '';
  conditionDialog.function = '';
  conditionDialog.rightValuename = '';
  conditionDialog.value = '';
  conditionDialog.category = 'String';
  conditionDialog.lengthValue = -1;
  conditionDialog.accuracy = -1;
  conditionDialog.format = '';
}

function appendCondition(node: any) {
  selectNodeRef = node;
  resetConditionDialog();
  conditionDialogAction.value = 'add';
  conditionDialogVisible.value = true;
}

function modifyCondition(node: any) {
  selectNodeRef = node;
  conditionDialogAction.value = 'modify';
  Object.assign(conditionDialog, node.data.config ?? {});
  conditionDialogVisible.value = true;
}

function deleteConditionFromTree(node: any) {
  const targetId = Number(node?.data?.id);
  if (!Number.isFinite(targetId) || targetId === 0) return;
  form.conditions = removeConditionNode(form.conditions, targetId);
}

function removeConditionNode(nodes: ConditionNode[], targetId: number): ConditionNode[] {
  return nodes
    .filter((item) => Number(item.id) !== targetId)
    .map((item) => ({
      ...item,
      children: removeConditionNode(item.children ?? [], targetId),
    }));
}

function saveCondition() {
  if (conditionDialogAction.value === 'add') {
    const targetNode = selectNodeRef?.data;
    if (targetNode) {
      targetNode.children.push({
        id: Date.now(),
        label: conditionDialog.leftValuename ?? '',
        header: 'node',
        expandable: true,
        children: [],
        config: { ...conditionDialog },
      });
    }
  } else {
    const targetNode = selectNodeRef?.data;
    if (targetNode) {
      targetNode.label = conditionDialog.leftValuename ?? '';
      targetNode.config = { ...conditionDialog };
    }
  }
  conditionDialogVisible.value = false;
}

// ─── ElTree 配置 ──────────────────────────────────────────────────────────────

const treeProps = {
  children: 'children',
  label: 'label',
};

/** 构建条件描述文本 */
function getConfigText(config?: ConditionConfig): string {
  if (!config) return '';
  const parts: string[] = [];
  if (config.function) parts.push(`函数: ${config.function}`);
  if (config.rightValuename) parts.push(`右字段: ${config.rightValuename}`);
  if (config.value) parts.push(`值: ${config.value}`);
  if (config.category) parts.push(`类型: ${config.category}`);
  parts.push(`取反: ${config.negate}`);
  return parts.join(', ');
}

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <div class="grid grid-cols-2 gap-x-4">
      <ElFormItem class="col-span-2" label="步骤名称" required>
        <ElInput v-model="form.name" placeholder="请输入步骤名称" />
      </ElFormItem>
      <ElFormItem label="True 发送至">
        <ElSelect
          v-model="form.sendTrueTo"
          class="w-full"
          clearable
          filterable
          placeholder="选择目标步骤"
        >
          <ElOption
            v-for="opt in nextStepOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="False 发送至">
        <ElSelect
          v-model="form.sendFalseTo"
          class="w-full"
          clearable
          filterable
          placeholder="选择目标步骤"
        >
          <ElOption
            v-for="opt in nextStepOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </ElSelect>
      </ElFormItem>
    </div>

    <!-- 条件树 -->
    <div class="mt-2">
      <span class="mb-2 block text-sm font-medium">条件</span>
      <ElTree
        ref="treeRef"
        :data="form.conditions"
        :props="treeProps"
        class="condition-tree rounded border border-gray-200 p-2"
        default-expand-all
        node-key="id"
      >
        <template #default="{ node, data }">
          <div class="flex items-center gap-2 py-1">
            <span class="text-sm font-medium">{{ data.label }}</span>
            <span v-if="data.config" class="text-xs text-gray-500">
              {{ getConfigText(data.config) }}
            </span>
            <div class="ml-auto flex gap-1">
              <ElButton
                plain
                size="small"
                type="primary"
                @click.stop="appendCondition({ data })"
              >
                添加
              </ElButton>
              <ElButton
                v-if="data.header !== 'root'"
                plain
                size="small"
                @click.stop="modifyCondition({ data })"
              >
                修改
              </ElButton>
              <ElButton
                v-if="data.header !== 'root'"
                plain
                size="small"
                type="danger"
                @click.stop="deleteConditionFromTree({ data })"
              >
                删除
              </ElButton>
            </div>
          </div>
        </template>
      </ElTree>
    </div>

    <!-- 条件编辑对话框 -->
    <ElDialog v-model="conditionDialogVisible" title="条件配置" width="600px">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="字段名">
          <ElSelect
            v-model="conditionDialog.leftValuename"
            class="w-full"
            clearable
            filterable
            placeholder="选择字段"
          >
            <ElOption
              v-for="f in sourceFields"
              :key="f"
              :label="f"
              :value="f"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="函数">
          <ElSelect
            v-model="conditionDialog.function"
            class="w-full"
            clearable
            placeholder="选择函数"
          >
            <ElOption
              v-for="fn in functions"
              :key="fn"
              :label="fn"
              :value="fn"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="右字段名">
          <ElSelect
            v-model="conditionDialog.rightValuename"
            :disabled="!!conditionDialog.value"
            class="w-full"
            clearable
            filterable
            placeholder="选择字段"
          >
            <ElOption
              v-for="f in sourceFields"
              :key="f"
              :label="f"
              :value="f"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="值">
          <ElInput
            v-model="conditionDialog.value"
            :disabled="!!conditionDialog.rightValuename"
            placeholder="请输入值"
          />
        </ElFormItem>
        <ElFormItem label="类型">
          <ElSelect
            v-model="conditionDialog.category"
            class="w-full"
            placeholder="选择类型"
          >
            <ElOption
              v-for="cat in categories"
              :key="cat"
              :label="cat"
              :value="cat"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="取反">
          <ElSelect
            v-model="conditionDialog.negate"
            class="w-full"
            placeholder="选择"
          >
            <ElOption v-for="n in negates" :key="n" :label="n" :value="n" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="格式">
          <ElSelect
            v-model="conditionDialog.format"
            class="w-full"
            clearable
            filterable
            placeholder="选择格式"
          >
            <ElOption
              v-for="fmt in currentFormats"
              :key="fmt"
              :label="fmt"
              :value="fmt"
            />
          </ElSelect>
        </ElFormItem>
        <div class="grid grid-cols-2 gap-x-3">
          <ElFormItem label="长度">
            <ElInputNumber
              v-model="conditionDialog.lengthValue"
              class="w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="精度">
            <ElInputNumber
              v-model="conditionDialog.accuracy"
              class="w-full"
              controls-position="right"
            />
          </ElFormItem>
        </div>
      </div>
      <template #footer>
        <ElButton @click="conditionDialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="saveCondition">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>
