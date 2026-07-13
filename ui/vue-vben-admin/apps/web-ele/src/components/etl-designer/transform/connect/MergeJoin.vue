<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, ref, toRef, watch } from 'vue';

import {
  ElButton,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import {
  isFormHydrating,
  useFormHydration,
  useKettleOptions,
  useSourceFields,
} from '../../composables';
import { useStepFieldPreviewContext } from '../../composables/stepFieldContext';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();
const fieldPreview = useStepFieldPreviewContext();

const stepFields = computed<Record<string, string[]>>(() => {
  if (!fieldPreview?.loaded.value) return {};
  return Object.fromEntries(
    Object.entries(fieldPreview.fieldsByStep.value).map(([id, fields]) => [
      id,
      fields.error ? [] : fields.outputFields,
    ]),
  );
});

const step1Field = ref<string[]>([]);
const step2Field = ref<string[]>([]);

const form = useFormHydration(
  {
    name: '',
    type: 'MergeJoin',
    distribute: true,
    fieldMappingData: [] as Array<{
      source: null | string;
      target: null | string;
    }>,
    joinType: 'INNER',
    step1: '',
    step2: '',
  },
  toRef(props, 'formData'),
  {
    onHydrated: () => {
      // stepFields 已在 setup 阶段同步填充，此处直接初始化字段列表
      if (form.step1) step1Field.value = stepFields.value[form.step1] || [];
      if (form.step2) step2Field.value = stepFields.value[form.step2] || [];
    },
  },
);

const { previousStepOptions } = useSourceFields(toRef(props, 'previousSteps'));
const { values: joinTypes } = useKettleOptions('merge-join.types');

watch(
  [() => form.step1, stepFields],
  ([val]) => {
    step1Field.value = stepFields.value[val] || [];
    if (!fieldPreview?.loaded.value || isFormHydrating()) return;
    // Remove mappings whose target (step1 field) is no longer available
    const valid = new Set(step1Field.value);
    form.fieldMappingData = form.fieldMappingData.filter(
      (m) => !m.target || valid.has(m.target),
    );
  },
  { immediate: true },
);

watch(
  [() => form.step2, stepFields],
  ([val]) => {
    step2Field.value = stepFields.value[val] || [];
    if (!fieldPreview?.loaded.value || isFormHydrating()) return;
    // Remove mappings whose source (step2 field) is no longer available
    const valid = new Set(step2Field.value);
    form.fieldMappingData = form.fieldMappingData.filter(
      (m) => !m.source || valid.has(m.source),
    );
  },
  { immediate: true },
);

function addFieldMapping() {
  form.fieldMappingData.push({ target: null, source: null });
}

function appendDiffFieldMapping() {
  const existing = new Set(form.fieldMappingData.map((m) => m.source));
  const allFields = step2Field.value;
  for (const field of allFields) {
    if (!existing.has(field)) {
      form.fieldMappingData.push({ target: null, source: field });
    }
  }
}

function addAllFieldMapping() {
  for (const field of step2Field.value) {
    form.fieldMappingData.push({ target: null, source: field });
  }
}

function clearAndAddFieldMapping() {
  form.fieldMappingData = [];
  addAllFieldMapping();
}

function deleteFieldMapping(index: number) {
  form.fieldMappingData.splice(index, 1);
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
  <div>
    <div class="grid grid-cols-2 gap-x-4">
      <ElFormItem label="名称">
        <ElInput v-model="form.name" placeholder="请输入名称" />
      </ElFormItem>
      <ElFormItem label="连接类型">
        <ElSelect
          v-model="form.joinType"
          class="w-full"
          clearable
          placeholder="选择连接类型"
        >
          <ElOption v-for="jt in joinTypes" :key="jt" :label="jt" :value="jt" />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="步骤1">
        <ElSelect
          v-model="form.step1"
          class="w-full"
          clearable
          filterable
          placeholder="选择步骤1"
        >
          <ElOption
            v-for="step in previousStepOptions"
            :key="step.value"
            :label="step.label"
            :value="String(step.value)"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="步骤2">
        <ElSelect
          v-model="form.step2"
          class="w-full"
          clearable
          filterable
          placeholder="选择步骤2"
        >
          <ElOption
            v-for="step in previousStepOptions"
            :key="step.value"
            :label="step.label"
            :value="String(step.value)"
          />
        </ElSelect>
      </ElFormItem>
    </div>

    <div class="mb-2 flex items-center justify-between">
      <span class="text-sm font-medium">合并字段</span>
      <ElDropdown
        size="small"
        split-button
        type="primary"
        @click="addFieldMapping"
      >
        添加
        <template #dropdown>
          <ElDropdownMenu>
            <ElDropdownItem @click="appendDiffFieldMapping">
              追加差异
            </ElDropdownItem>
            <ElDropdownItem @click="addAllFieldMapping">
              添加全部
            </ElDropdownItem>
            <ElDropdownItem @click="clearAndAddFieldMapping">
              清除并添加
            </ElDropdownItem>
          </ElDropdownMenu>
        </template>
      </ElDropdown>
    </div>

    <ElTable :data="form.fieldMappingData" border max-height="400" stripe>
      <ElTableColumn label="操作" width="70">
        <template #default="{ $index }">
          <ElButton
            link
            size="small"
            type="danger"
            @click="deleteFieldMapping($index)"
          >
            删除
          </ElButton>
        </template>
      </ElTableColumn>
      <ElTableColumn label="步骤1字段" min-width="150">
        <template #default="{ row }">
          <ElSelect
            v-model="row.target"
            class="w-full"
            filterable
            placeholder="选择字段"
            size="small"
          >
            <ElOption v-for="f in step1Field" :key="f" :label="f" :value="f" />
          </ElSelect>
        </template>
      </ElTableColumn>
      <ElTableColumn label="步骤2字段" min-width="150">
        <template #default="{ row }">
          <ElSelect
            v-model="row.source"
            class="w-full"
            filterable
            placeholder="选择字段"
            size="small"
          >
            <ElOption v-for="f in step2Field" :key="f" :label="f" :value="f" />
          </ElSelect>
        </template>
      </ElTableColumn>
    </ElTable>
  </div>
</template>
