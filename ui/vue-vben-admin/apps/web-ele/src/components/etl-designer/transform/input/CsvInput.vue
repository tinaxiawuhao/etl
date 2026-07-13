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
    delimiter: '',
    enclosure: '',
    bufferSize: '',
    lazyConversion: true,
    header: true,
    rowNumField: '',
    runningInParallel: false,
    newlinePossible: false,
    encoding: 'UTF-8',
    parameters: [] as ParameterRow[],
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const { options: trimTypeOptions } = useKettleOptions('value-meta.trim-types');

const encodingOptions = [
  'Big5',
  'Big5-HKSCS',
  'CESU-8',
  'EUC-JP',
  'EUC-KR',
  'GB18030',
  'GB2312',
  'GBK',
  'ISO-8859-1',
  'ISO-8859-2',
  'ISO-8859-15',
  'ISO-2022-JP',
  'ISO-2022-KR',
  'KOI8-R',
  'KOI8-U',
  'Shift_JIS',
  'TIS-620',
  'US-ASCII',
  'UTF-8',
  'UTF-16',
  'UTF-16BE',
  'UTF-16LE',
  'UTF-32',
  'UTF-32BE',
  'UTF-32LE',
  'windows-1250',
  'windows-1251',
  'windows-1252',
  'windows-1253',
  'windows-1254',
  'windows-1255',
  'windows-1256',
  'windows-1257',
  'windows-1258',
  'windows-31j',
];

const downloadDirOptions = ref<DownloadDirOption[]>([]);

onMounted(async () => {
  const ctx = props.shellContext;
  if (!ctx?.projectId) return;
  try {
    const list = await requestClient.post<any[]>('/attachmentStorageList', {
      projectId: ctx.projectId,
      shellParentId: ctx.parentId,
    });
    downloadDirOptions.value = list.map((ele) => ({
      label: ele.shellName,
      relativePath: ele.storageDirRelative,
      value: ele.storageDir,
    }));
  } catch {
    // ignore
  }
});

function insertTab() {
  form.delimiter = `${form.delimiter || ''}\t`;
}

function addParameter() {
  form.parameters.push({
    field: null,
    category: 'String',
    formatValue: null,
    lengthValue: -1,
    accuracy: -1,
    currency: null,
    decimal: null,
    groupBy: null,
    trimType: null,
  });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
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
  <ElTabs model-value="basic">
    <ElTabPane label="基础配置" name="basic">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="名称">
          <ElInput v-model="form.name" placeholder="请输入名称" />
        </ElFormItem>
        <ElFormItem label="下载目录">
          <ElSelect
            v-model="form.downloadDir"
            class="w-full"
            clearable
            placeholder="选择下载目录"
          >
            <ElOption
              v-for="opt in downloadDirOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            >
              <span>{{ opt.label }}</span>
              <span class="text-muted-foreground ml-2 text-xs">
                相对路径: {{ opt.relativePath }}
              </span>
            </ElOption>
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="文件名">
          <ElInput v-model="form.filename" placeholder="请输入文件名" />
        </ElFormItem>
        <ElFormItem label="分隔符">
          <div class="flex w-full items-center gap-2">
            <ElInput
              v-model="form.delimiter"
              class="flex-1"
              placeholder="分隔符"
            />
            <ElButton size="small" @click="insertTab">插入TAB</ElButton>
          </div>
        </ElFormItem>
        <ElFormItem label="包围符">
          <ElInput v-model="form.enclosure" placeholder="包围符" />
        </ElFormItem>
        <ElFormItem label="缓冲区大小">
          <ElInput v-model="form.bufferSize" placeholder="缓冲区大小" />
        </ElFormItem>
        <ElFormItem label="行号字段">
          <ElInput v-model="form.rowNumField" placeholder="行号字段名" />
        </ElFormItem>
        <ElFormItem label="编码">
          <ElSelect
            v-model="form.encoding"
            class="w-full"
            filterable
            placeholder="选择编码"
          >
            <ElOption
              v-for="enc in encodingOptions"
              :key="enc"
              :label="enc"
              :value="enc"
            />
          </ElSelect>
        </ElFormItem>
      </div>

      <div class="my-3 flex flex-wrap gap-4">
        <ElCheckbox v-model="form.header">包含表头</ElCheckbox>
        <ElCheckbox v-model="form.lazyConversion">延迟转换</ElCheckbox>
        <ElCheckbox v-model="form.runningInParallel">并行运行</ElCheckbox>
        <ElCheckbox v-model="form.newlinePossible">
          字段中可能包含换行符
        </ElCheckbox>
      </div>
    </ElTabPane>
    <ElTabPane label="字段定义" name="fields">
      <div class="mb-2 flex justify-end">
        <ElButton size="small" type="primary" @click="addParameter">
          添加
        </ElButton>
      </div>

      <ElTable :data="form.parameters" border max-height="400" stripe>
        <ElTableColumn label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteParameter($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="字段名" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.field" placeholder="字段名" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="类型" min-width="110">
          <template #default="{ row }">
            <ElSelect v-model="row.category" class="w-full" size="small">
              <ElOption
                v-for="cat in categories"
                :key="cat"
                :label="cat"
                :value="cat"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="格式" min-width="160">
          <template #default="{ row }">
            <ElSelect
              v-model="row.formatValue"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="fmt in formats"
                :key="fmt"
                :label="fmt"
                :value="fmt"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="长度" width="90">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.lengthValue"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="精度" width="90">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.accuracy"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="货币格式" min-width="100">
          <template #default="{ row }">
            <ElInput
              v-model="row.currency"
              placeholder="货币格式"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="十进制" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.decimal" placeholder="十进制" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="分组" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="去除空格" min-width="100">
          <template #default="{ row }">
            <ElSelect
              v-model="row.trimType"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="opt in trimTypeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElTabPane>
  </ElTabs>
</template>
