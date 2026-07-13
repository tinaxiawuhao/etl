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

import {
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  accuracy: number;
  category: string;
  currency: null | string;
  decimal: null | string;
  field: null | string;
  formatValue: null | string;
  groupBy: null | string;
  lengthValue: number;
  path: null | string;
  removeBlank: null | string;
  repeat: null | string;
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
    wildcard: '',
    sourceFrom: 'file',
    downloadDir: '',
    valueField: '',
    ignoreEmptyFile: false,
    notFailIfNoFile: true,
    ignoreMissingPath: true,
    defaultPathLeafToNull: true,
    includeNullValue: false,
    rowLimit: 0,
    parameters: [] as ParameterRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const { values: removeBlankOptions } = useKettleOptions(
  'value-meta.trim-types',
);

const sourceFromOptions = [
  { value: 'file', label: '文件' },
  { value: 'stream', label: '流' },
];

const yesOrNo = ['Y', 'N'];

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

function addParameter() {
  form.parameters.push({
    field: null,
    path: null,
    category: 'String',
    lengthValue: -1,
    accuracy: -1,
    formatValue: null,
    currency: null,
    decimal: null,
    groupBy: null,
    removeBlank: null,
    repeat: null,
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
        <ElFormItem label="数据来源">
          <ElSelect v-model="form.sourceFrom" class="w-full">
            <ElOption
              v-for="opt in sourceFromOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="下载目录">
          <ElSelect
            v-model="form.downloadDir"
            :disabled="form.sourceFrom === 'stream'"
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
          <ElInput
            v-model="form.filename"
            :disabled="form.sourceFrom === 'stream'"
            placeholder="请输入文件名"
          />
        </ElFormItem>
        <ElFormItem label="通配符">
          <ElInput
            v-model="form.wildcard"
            :disabled="form.sourceFrom === 'stream'"
            placeholder="通配符"
          />
        </ElFormItem>
        <ElFormItem label="来源字段">
          <ElSelect
            v-model="form.valueField"
            :disabled="form.sourceFrom === 'file'"
            class="w-full"
            clearable
            filterable
            placeholder="选择来源字段"
          >
            <ElOption
              v-for="field in sourceFields"
              :key="field"
              :label="field"
              :value="field"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="记录数限制">
          <ElInputNumber
            v-model="form.rowLimit"
            :min="0"
            class="!w-full"
            controls-position="right"
          />
        </ElFormItem>
      </div>

      <div class="my-3 flex flex-wrap gap-4">
        <ElCheckbox v-model="form.includeNullValue">包含空值</ElCheckbox>
        <ElCheckbox v-model="form.ignoreEmptyFile">忽略空文件</ElCheckbox>
        <ElCheckbox v-model="form.notFailIfNoFile">无文件时不报错</ElCheckbox>
        <ElCheckbox v-model="form.ignoreMissingPath">忽略缺失路径</ElCheckbox>
        <ElCheckbox v-model="form.defaultPathLeafToNull">
          路径叶节点默认为null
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
        <ElTableColumn label="JSON路径" min-width="120">
          <template #default="{ row }">
            <ElInput
              v-model="row.path"
              placeholder="$.path.to.field"
              size="small"
            />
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
        <ElTableColumn label="分组" min-width="80">
          <template #default="{ row }">
            <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="去除空格" min-width="100">
          <template #default="{ row }">
            <ElSelect
              v-model="row.removeBlank"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="opt in removeBlankOptions"
                :key="opt"
                :label="opt"
                :value="opt"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="重复" width="80">
          <template #default="{ row }">
            <ElSelect
              v-model="row.repeat"
              class="w-full"
              clearable
              size="small"
            >
              <ElOption
                v-for="yn in yesOrNo"
                :key="yn"
                :label="yn"
                :value="yn"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElTabPane>
    <ElTabPane label="运行参数" name="runningConfig">
      <ElFormItem label="并行数">
        <ElInputNumber
          v-model="form.parallel"
          :disabled="forbiddenParallel"
          :max="100"
          :min="1"
        />
      </ElFormItem>
    </ElTabPane>
  </ElTabs>
</template>
