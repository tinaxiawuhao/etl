<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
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
    filename: '',
    suffix: 'xml',
    encoding: 'UTF-8',
    mainElement: 'rows',
    repeatElement: 'row',
    nameSpace: '',
    zipped: false,
    append: false,
    doNotOpenNewFileInit: false,
    dateInFilename: false,
    timeInFilename: false,
    splitEvery: 0,
    parameters: [] as Array<{ field: string; element: string }>,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ field: '', element: '' });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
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
          <ElFormItem label="文件名">
            <ElInput v-model="form.filename" placeholder="输出文件名" />
          </ElFormItem>
          <ElFormItem label="扩展名">
            <ElInput v-model="form.suffix" placeholder="xml" />
          </ElFormItem>
          <ElFormItem label="编码">
            <ElInput v-model="form.encoding" placeholder="UTF-8" />
          </ElFormItem>
          <ElFormItem label="主元素">
            <ElInput v-model="form.mainElement" placeholder="rows" />
          </ElFormItem>
          <ElFormItem label="重复元素">
            <ElInput v-model="form.repeatElement" placeholder="row" />
          </ElFormItem>
          <ElFormItem label="命名空间">
            <ElInput v-model="form.nameSpace" placeholder="命名空间（可选）" />
          </ElFormItem>
          <ElFormItem label="分割行数">
            <ElInputNumber v-model="form.splitEvery" :min="0" class="!w-full" />
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.zipped">压缩</ElCheckbox>
          <ElCheckbox v-model="form.append">追加</ElCheckbox>
          <ElCheckbox v-model="form.doNotOpenNewFileInit">不初始化新文件</ElCheckbox>
          <ElCheckbox v-model="form.dateInFilename">文件名含日期</ElCheckbox>
          <ElCheckbox v-model="form.timeInFilename">文件名含时间</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="字段映射" name="fields">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addParameter">添加字段</ElButton>
        </div>
        <ElTable :data="form.parameters" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteParameter($index)">删除</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段名" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.field" size="small" placeholder="选择字段" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="XML元素名" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.element" size="small" placeholder="XML元素名" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
