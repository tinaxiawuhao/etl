<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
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

import { useFormHydration, useSourceFields } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    resultFieldName: 'checksum',
    checkSumType: 'CRC32',
    resultType: 'String',
    evaluationMethod: 'Simple',
    fieldSeparatorString: '',
    fields: [] as Array<{ fieldName: string }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const checkSumTypeOptions = ['CRC32', 'CRC16', 'Adler32', 'MD5', 'SHA-1'];
const resultTypeOptions = ['String', 'Integer', 'BigNumber'];
const evaluationMethodOptions = ['Simple', 'Binary'];

function addField() {
  form.fields.push({ fieldName: '' });
}

function deleteField(index: number) {
  form.fields.splice(index, 1);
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
          <ElFormItem label="结果字段名">
            <ElInput v-model="form.resultFieldName" placeholder="checksum" />
          </ElFormItem>
          <ElFormItem label="校验算法">
            <ElSelect v-model="form.checkSumType" class="w-full">
              <ElOption v-for="t in checkSumTypeOptions" :key="t" :label="t" :value="t" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="结果类型">
            <ElSelect v-model="form.resultType" class="w-full">
              <ElOption v-for="t in resultTypeOptions" :key="t" :label="t" :value="t" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="求值方式">
            <ElSelect v-model="form.evaluationMethod" class="w-full">
              <ElOption v-for="t in evaluationMethodOptions" :key="t" :label="t" :value="t" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="字段分隔符">
            <ElInput v-model="form.fieldSeparatorString" placeholder="（可选）" />
          </ElFormItem>
          <ElFormItem label="并行数">
            <ElInputNumber v-model="form.parallel" :max="100" :min="1" />
          </ElFormItem>
        </div>
      </ElTabPane>

      <ElTabPane label="校验字段" name="fields">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addField">添加字段</ElButton>
        </div>
        <ElTable :data="form.fields" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteField($index)">删除</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段名" min-width="200">
            <template #default="{ row }">
              <ElSelect v-model="row.fieldName" filterable size="small" placeholder="选择字段">
                <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
