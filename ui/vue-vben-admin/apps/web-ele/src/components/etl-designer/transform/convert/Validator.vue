<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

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

import { useFormHydration, useSourceFields, useKettleOptions } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    validatingAll: true,
    concatenatingErrors: false,
    concatenationSeparator: ', ',
    validations: [] as Array<Record<string, any>>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const { values: dataTypes } = useKettleOptions('value-meta.types');

function addValidation() {
  form.validations.push({
    fieldName: '',
    dataType: 'String',
    maximumLength: '',
    minimumLength: '',
    minimumValue: '',
    maximumValue: '',
    nullAllowed: true,
    errorCode: '',
    errorDescription: '',
    dataTypeVerified: true,
    allowedValues: '',
  });
}

function deleteValidation(index: number) {
  form.validations.splice(index, 1);
}

function submitForm() {
  return { state: true, mxCellProperties: { ...form } };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="basic" class="step-tabs">
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>
          <ElFormItem label="并行数">
            <ElInputNumber v-model="form.parallel" :max="100" :min="1" />
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.validatingAll">校验所有字段</ElCheckbox>
          <ElCheckbox v-model="form.concatenatingErrors">合并错误信息</ElCheckbox>
        </div>
        <ElFormItem v-if="form.concatenatingErrors" label="错误分隔符">
          <ElInput v-model="form.concatenationSeparator" placeholder=", " />
        </ElFormItem>
      </ElTabPane>

      <ElTabPane label="校验规则" name="validations">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addValidation">添加规则</ElButton>
        </div>
        <ElTable :data="form.validations" border max-height="500" stripe size="small">
          <ElTableColumn label="操作" width="60">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteValidation($index)">删</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段名" min-width="120">
            <template #default="{ row }">
              <ElSelect v-model="row.fieldName" filterable size="small" placeholder="选择字段">
                <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="数据类型" min-width="100">
            <template #default="{ row }">
              <ElSelect v-model="row.dataType" size="small" filterable>
                <ElOption v-for="t in dataTypes" :key="t" :label="t" :value="t" />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="最小长度" width="80">
            <template #default="{ row }">
              <ElInput v-model="row.minimumLength" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最大长度" width="80">
            <template #default="{ row }">
              <ElInput v-model="row.maximumLength" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最小值" width="80">
            <template #default="{ row }">
              <ElInput v-model="row.minimumValue" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最大值" width="80">
            <template #default="{ row }">
              <ElInput v-model="row.maximumValue" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="允许空值" width="70">
            <template #default="{ row }">
              <ElCheckbox v-model="row.nullAllowed" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="错误码" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.errorCode" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="错误描述" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.errorDescription" size="small" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
