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
import { useFormHydration, useSourceFields } from '../../composables';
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
    Object.entries(fieldPreview.fieldsByStep.value).map(([id, step]) => [
      id,
      step.error ? [] : step.outputFields,
    ]),
  );
});

const form = useFormHydration({
  name: '',
  oldDatasource: '' as string,
  newDatasource: '' as string,
  flagField: 'flagField',
  keys: [] as Array<{ field: string }>,
  values: [] as Array<{ field: string }>,
}, toRef(props, 'formData'), {
  onHydrated: () => {
    if (form.oldDatasource) {
      fields.value = stepFields.value[form.oldDatasource] || [];
    }
  },
});

const { sourceFields: _sourceFields, previousStepOptions } = useSourceFields(toRef(props, 'previousSteps'));

const fields = ref<string[]>([]);

watch(
  [() => form.oldDatasource, stepFields],
  ([val]) => {
    fields.value = val ? (stepFields.value[val] || []) : [];
  },
  { immediate: true },
);

// Key operations
function addKey() {
  form.keys.push({ field: '' });
}

function appendKey() {
  const existing = new Set(form.keys.map((k) => k.field));
  for (const field of fields.value) {
    if (!existing.has(field)) {
      form.keys.push({ field });
    }
  }
}

function addAllKey() {
  for (const field of fields.value) {
    form.keys.push({ field });
  }
}

function clearAndAddKey() {
  form.keys = [];
  addAllKey();
}

function deleteKey(index: number) {
  form.keys.splice(index, 1);
}

// Value operations
function addValue() {
  form.values.push({ field: '' });
}

function appendValue() {
  const existing = new Set(form.values.map((v) => v.field));
  for (const field of fields.value) {
    if (!existing.has(field)) {
      form.values.push({ field });
    }
  }
}

function addAllValue() {
  for (const field of fields.value) {
    form.values.push({ field });
  }
}

function clearAndAddValue() {
  form.values = [];
  addAllValue();
}

function deleteValue(index: number) {
  form.values.splice(index, 1);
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
        <ElFormItem label="标记字段">
          <ElInput v-model="form.flagField" placeholder="标记字段名" />
        </ElFormItem>
        <ElFormItem label="参考步骤（旧数据）">
          <ElSelect v-model="form.oldDatasource" clearable class="w-full" filterable placeholder="选择步骤">
            <ElOption
              v-for="step in previousStepOptions"
              :key="step.value"
              :label="step.label"
              :value="String(step.value)"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="比较步骤（新数据）">
          <ElSelect v-model="form.newDatasource" clearable class="w-full" filterable placeholder="选择步骤">
            <ElOption
              v-for="step in previousStepOptions"
              :key="step.value"
              :label="step.label"
              :value="String(step.value)"
            />
          </ElSelect>
        </ElFormItem>
      </div>

      <div class="grid grid-cols-2 gap-x-4">
        <!-- Key Fields Table -->
        <div>
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-medium">键字段</span>
            <ElDropdown split-button type="primary" @click="addKey" size="small">
              添加
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem @click="appendKey">追加差异</ElDropdownItem>
                  <ElDropdownItem @click="addAllKey">添加全部</ElDropdownItem>
                  <ElDropdownItem @click="clearAndAddKey">清除并添加</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>
          <ElTable :data="form.keys" border max-height="300" stripe>
            <ElTableColumn label="操作" width="70">
              <template #default="{ $index }">
                <ElButton link size="small" type="danger" @click="deleteKey($index)">
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
            <ElTableColumn label="字段" min-width="150">
              <template #default="{ row }">
                <ElSelect v-model="row.field" class="w-full" filterable placeholder="选择字段" size="small">
                  <ElOption v-for="f in fields" :key="f" :label="f" :value="f" />
                </ElSelect>
              </template>
            </ElTableColumn>
          </ElTable>
        </div>

        <!-- Value Fields Table -->
        <div>
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-medium">值字段</span>
            <ElDropdown split-button type="primary" @click="addValue" size="small">
              添加
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem @click="appendValue">追加差异</ElDropdownItem>
                  <ElDropdownItem @click="addAllValue">添加全部</ElDropdownItem>
                  <ElDropdownItem @click="clearAndAddValue">清除并添加</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>
          <ElTable :data="form.values" border max-height="300" stripe>
            <ElTableColumn label="操作" width="70">
              <template #default="{ $index }">
                <ElButton link size="small" type="danger" @click="deleteValue($index)">
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
            <ElTableColumn label="字段" min-width="150">
              <template #default="{ row }">
                <ElSelect v-model="row.field" class="w-full" filterable placeholder="选择字段" size="small">
                  <ElOption v-for="f in fields" :key="f" :label="f" :value="f" />
                </ElSelect>
              </template>
            </ElTableColumn>
          </ElTable>
        </div>
      </div>
  </div>
</template>
