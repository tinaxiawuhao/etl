<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, ref, toRef, watch } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  isFormHydrating,
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';
import { useStepFieldPreviewContext } from '../../composables/stepFieldContext';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();
const fieldPreview = useStepFieldPreviewContext();

const form = useFormHydration(
  {
    name: '',
    lookupStep: '',
    inputSorted: false,
    memoryPreservation: false,
    usingSortedList: false,
    usingIntegerPair: false,
    keyMappingData: [] as Array<{
      source: null | string;
      target: null | string;
    }>,
    fieldMappingData: [] as Array<{
      category: null | string;
      defaultValue: null | string;
      fieldName: null | string;
      target: null | string;
    }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { previousStepOptions, sourceFields } = useSourceFields(
  toRef(props, 'previousSteps'),
);
const { values: categories } = useKettleOptions('value-meta.types');

const stepFields = computed<Record<string, string[]>>(() => {
  if (!fieldPreview?.loaded.value) return {};
  return Object.fromEntries(
    Object.entries(fieldPreview.fieldsByStep.value).map(([id, fields]) => [
      id,
      fields.error ? [] : fields.outputFields,
    ]),
  );
});

const lookupFields = ref<string[]>([]);

watch(
  [() => form.lookupStep, stepFields],
  ([val]) => {
    lookupFields.value = stepFields.value[val] || [];
    if (!fieldPreview?.loaded.value || isFormHydrating()) return;
    const valid = new Set(lookupFields.value);
    form.keyMappingData = form.keyMappingData.filter(
      (m) => !m.target || valid.has(m.target),
    );
    form.fieldMappingData = form.fieldMappingData.filter(
      (m) => !m.target || valid.has(m.target),
    );
  },
  { immediate: true },
);

function addKeyMapping() {
  form.keyMappingData.push({
    source: null,
    target: null,
  });
}

function deleteKeyMapping(index: number) {
  form.keyMappingData.splice(index, 1);
}

function addFieldMapping() {
  form.fieldMappingData.push({
    target: null,
    fieldName: null,
    defaultValue: null,
    category: null,
  });
}

function addAllLookupFields() {
  for (const field of lookupFields.value) {
    form.fieldMappingData.push({
      target: field,
      fieldName: field,
      defaultValue: null,
      category: null,
    });
  }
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
  <div class="w-full">
    <ElTabs class="step-tabs" model-value="basic">
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>
          <ElFormItem label="查询步骤">
            <ElSelect
              v-model="form.lookupStep"
              class="w-full"
              clearable
              filterable
              placeholder="选择查询流步骤"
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
        <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
          <ElCheckbox v-model="form.inputSorted">输入已排序</ElCheckbox>
          <ElCheckbox v-model="form.memoryPreservation">保留内存</ElCheckbox>
          <ElCheckbox v-model="form.usingSortedList">使用排序列表</ElCheckbox>
          <ElCheckbox v-model="form.usingIntegerPair">使用整数对</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="查询字段" name="key">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addKeyMapping">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.keyMappingData" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteKeyMapping($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="主流字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="field in sourceFields"
                  :key="field"
                  :label="field"
                  :value="field"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="查询流字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.target"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="field in lookupFields"
                  :key="field"
                  :label="field"
                  :value="field"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="返回字段" name="field">
        <div class="mb-2 flex justify-end gap-2">
          <ElButton size="small" @click="addAllLookupFields">
            添加全部
          </ElButton>
          <ElButton size="small" type="primary" @click="addFieldMapping">
            添加
          </ElButton>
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
          <ElTableColumn label="查询流字段" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.target"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
              >
                <ElOption
                  v-for="field in lookupFields"
                  :key="field"
                  :label="field"
                  :value="field"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="新名称" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.fieldName"
                placeholder="新名称"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="默认值" min-width="120">
            <template #default="{ row }">
              <ElInput
                v-model="row.defaultValue"
                placeholder="默认值"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="类型" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.category"
                class="w-full"
                filterable
                placeholder="选择类型"
                size="small"
              >
                <ElOption
                  v-for="category in categories"
                  :key="category"
                  :label="category"
                  :value="category"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="运行参数" name="runningConfig">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="并行数">
            <ElInputNumber
              v-model="form.parallel"
              :disabled="forbiddenParallel"
              :max="100"
              :min="1"
            />
          </ElFormItem>
          <ElFormItem label="分发">
            <ElCheckbox v-model="form.distribute">分发记录</ElCheckbox>
          </ElFormItem>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
