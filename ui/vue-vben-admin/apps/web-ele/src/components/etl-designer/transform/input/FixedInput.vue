<script lang="ts" setup>
import type { ShellContext, StepNode } from '../../types';

import { onMounted, ref, toRef } from 'vue';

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

import { requestClient } from '#/api/request';

import { useFormHydration, useKettleOptions } from '../../composables';

interface ParameterRow {
  accuracy: number;
  category: string;
  currency: null | string;
  decimal: null | string;
  field: null | string;
  formatValue: null | string;
  groupBy: null | string;
  lengthValue: number;
  trimType: null | string;
  width: number;
}

interface DownloadDirOption {
  label: string;
  relativePath: string;
  value: string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    filename: '',
    downloadDir: '',
    bufferSize: '5000',
    lazyConversion: true,
    headerPresent: false,
    lineWidth: '',
    lineFeedPresent: true,
    runningInParallel: false,
    fileType: 'mixed',
    encoding: 'UTF-8',
    parameters: [] as ParameterRow[],
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { values: categories } = useKettleOptions('value-meta.types');
const { options: trimTypeOptions } = useKettleOptions('value-meta.trim-types');
const downloadDirs = ref<DownloadDirOption[]>([]);

const fileTypeOptions = [
  { label: '无', value: 'none' },
  { label: 'Unix', value: 'unix' },
  { label: 'DOS', value: 'dos' },
  { label: '混合', value: 'mixed' },
];

const encodingOptions = ['UTF-8', 'GBK', 'GB2312', 'GB18030', 'Big5', 'ISO-8859-1'];

async function loadDownloadDirs() {
  const ctx = props.shellContext;
  if (!ctx?.projectId) return;
  try {
    const list = await requestClient.post<any[]>('/attachmentStorageList', {
      projectId: ctx.projectId,
      shellParentId: ctx.parentId,
    });
    downloadDirs.value = list.map((ele) => ({
      label: ele.shellName,
      relativePath: ele.storageDirRelative,
      value: ele.storageDir,
    }));
  } catch {
    downloadDirs.value = [];
  }
}

onMounted(loadDownloadDirs);

function addParameter() {
  form.parameters.push({
    accuracy: 0,
    category: 'String',
    currency: null,
    decimal: null,
    field: null,
    formatValue: null,
    groupBy: null,
    lengthValue: -1,
    trimType: 'none',
    width: 0,
  });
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
          <ElFormItem label="文件目录">
            <ElSelect v-model="form.downloadDir" filterable class="w-full" placeholder="选择目录">
              <ElOption v-for="d in downloadDirs" :key="d.value" :label="d.label" :value="d.value" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="文件名">
            <ElInput v-model="form.filename" placeholder="文件名" />
          </ElFormItem>
          <ElFormItem label="行宽">
            <ElInput v-model="form.lineWidth" placeholder="固定行宽" />
          </ElFormItem>
          <ElFormItem label="缓冲区大小">
            <ElInput v-model="form.bufferSize" placeholder="5000" />
          </ElFormItem>
          <ElFormItem label="文件类型">
            <ElSelect v-model="form.fileType" class="w-full">
              <ElOption v-for="f in fileTypeOptions" :key="f.value" :label="f.label" :value="f.value" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="编码">
            <ElSelect v-model="form.encoding" filterable class="w-full">
              <ElOption v-for="e in encodingOptions" :key="e" :label="e" :value="e" />
            </ElSelect>
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.headerPresent">包含表头</ElCheckbox>
          <ElCheckbox v-model="form.lineFeedPresent">包含换行符</ElCheckbox>
          <ElCheckbox v-model="form.lazyConversion">延迟转换</ElCheckbox>
          <ElCheckbox v-model="form.runningInParallel">并行运行</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="字段定义" name="fields">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addParameter">添加字段</ElButton>
        </div>
        <ElTable :data="form.parameters" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteParameter($index)">删除</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段名" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.field" size="small" placeholder="字段名" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="类型" min-width="100">
            <template #default="{ row }">
              <ElSelect v-model="row.category" size="small" filterable>
                <ElOption v-for="c in categories" :key="c" :label="c" :value="c" />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="宽度" width="80">
            <template #default="{ row }">
              <ElInput v-model="row.width" size="small" type="number" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="格式" min-width="100">
            <template #default="{ row }">
              <ElInput v-model="row.formatValue" size="small" placeholder="格式" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="去空格" min-width="100">
            <template #default="{ row }">
              <ElSelect v-model="row.trimType" size="small">
                <ElOption v-for="t in trimTypeOptions" :key="t" :label="t" :value="t" />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
