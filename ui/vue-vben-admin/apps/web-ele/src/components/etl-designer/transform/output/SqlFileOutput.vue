<script lang="ts" setup>
import type { ShellContext, StepNode } from '../../types';

import { computed, toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import CodeEditor from '../../base/CodeEditor.vue';
import DatasourceSelect from '../../base/DatasourceSelect.vue';
import { useFormHydration, useDatasource } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    datasource: undefined as number | undefined,
    filename: '',
    suffix: 'sql',
    tablename: '',
    encoding: 'UTF-8',
    dateFormat: 'yyyy/MM/dd',
    append: false,
    createTable: false,
    truncateTable: false,
    startNewLine: false,
    addToResult: false,
    createParentFolder: true,
    doNotOpenNewFileInit: false,
    splitEvery: 0,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { datasourceOptions } = useDatasource(toRef(props, 'shellContext'));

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
          <ElFormItem label="数据源">
            <DatasourceSelect v-model="form.datasource" :options="datasourceOptions" />
          </ElFormItem>
          <ElFormItem label="文件名">
            <ElInput v-model="form.filename" placeholder="输出SQL文件名" />
          </ElFormItem>
          <ElFormItem label="扩展名">
            <ElInput v-model="form.suffix" placeholder="sql" />
          </ElFormItem>
          <ElFormItem label="目标表名">
            <ElInput v-model="form.tablename" placeholder="目标表名" />
          </ElFormItem>
          <ElFormItem label="编码">
            <ElInput v-model="form.encoding" placeholder="UTF-8" />
          </ElFormItem>
          <ElFormItem label="日期格式">
            <ElInput v-model="form.dateFormat" placeholder="yyyy/MM/dd" />
          </ElFormItem>
          <ElFormItem label="分割行数">
            <ElInputNumber v-model="form.splitEvery" :min="0" class="!w-full" />
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.createTable">生成CREATE TABLE</ElCheckbox>
          <ElCheckbox v-model="form.truncateTable">生成TRUNCATE</ElCheckbox>
          <ElCheckbox v-model="form.append">追加</ElCheckbox>
          <ElCheckbox v-model="form.startNewLine">每行新起一行</ElCheckbox>
          <ElCheckbox v-model="form.createParentFolder">创建父目录</ElCheckbox>
          <ElCheckbox v-model="form.doNotOpenNewFileInit">不初始化新文件</ElCheckbox>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
