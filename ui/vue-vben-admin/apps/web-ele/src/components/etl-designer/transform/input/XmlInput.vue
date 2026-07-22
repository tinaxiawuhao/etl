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
  ElTabPane,
  ElTabs,
} from 'element-plus';

import { requestClient } from '#/api/request';

import { useFormHydration } from '../../composables';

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
    defaultStringLen: '100',
    rowLimit: '0',
    enableNamespaces: false,
    enableTrim: true,
    nrRowsToSkip: '0',
    xmlFileName: 'xml_filename',
    xmlRowNumber: 'xml_row_number',
    xmlDataTypeNumeric: 'xml_data_type_numeric',
    xmlDataTypeDescription: 'xml_data_type_description',
    xmlLocationLine: 'xml_location_line',
    xmlLocationColumn: 'xml_location_column',
    xmlElementId: 'xml_element_id',
    xmlParentElementId: 'xml_parent_element_id',
    xmlElementLevel: 'xml_element_level',
    xmlPath: 'xml_path',
    xmlParentPath: 'xml_parent_path',
    xmlDataName: 'xml_data_name',
    xmlDataValue: 'xml_data_value',
    encoding: 'UTF-8',
    distribute: true,
  },
  toRef(props, 'formData'),
);

const downloadDirs = ref<DownloadDirOption[]>([]);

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
            <ElInput v-model="form.filename" placeholder="XML文件名" />
          </ElFormItem>
          <ElFormItem label="编码">
            <ElSelect v-model="form.encoding" filterable class="w-full">
              <ElOption v-for="e in encodingOptions" :key="e" :label="e" :value="e" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="行数限制">
            <ElInput v-model="form.rowLimit" placeholder="0" />
          </ElFormItem>
          <ElFormItem label="跳过行数">
            <ElInput v-model="form.nrRowsToSkip" placeholder="0" />
          </ElFormItem>
          <ElFormItem label="默认字符串长度">
            <ElInput v-model="form.defaultStringLen" placeholder="100" />
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.enableNamespaces">启用命名空间</ElCheckbox>
          <ElCheckbox v-model="form.enableTrim">启用去空格</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="输出字段" name="fields">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="文件名字段">
            <ElInput v-model="form.xmlFileName" placeholder="文件名字段" />
          </ElFormItem>
          <ElFormItem label="行号字段">
            <ElInput v-model="form.xmlRowNumber" placeholder="行号字段" />
          </ElFormItem>
          <ElFormItem label="路径字段">
            <ElInput v-model="form.xmlPath" placeholder="XML路径字段" />
          </ElFormItem>
          <ElFormItem label="父路径字段">
            <ElInput v-model="form.xmlParentPath" placeholder="父路径字段" />
          </ElFormItem>
          <ElFormItem label="数据名字段">
            <ElInput v-model="form.xmlDataName" placeholder="数据名字段" />
          </ElFormItem>
          <ElFormItem label="数据值字段">
            <ElInput v-model="form.xmlDataValue" placeholder="数据值字段" />
          </ElFormItem>
          <ElFormItem label="元素ID字段">
            <ElInput v-model="form.xmlElementId" placeholder="元素ID字段" />
          </ElFormItem>
          <ElFormItem label="父元素ID字段">
            <ElInput v-model="form.xmlParentElementId" placeholder="父元素ID字段" />
          </ElFormItem>
          <ElFormItem label="元素层级字段">
            <ElInput v-model="form.xmlElementLevel" placeholder="元素层级字段" />
          </ElFormItem>
          <ElFormItem label="数据类型字段">
            <ElInput v-model="form.xmlDataTypeDescription" placeholder="数据类型描述字段" />
          </ElFormItem>
          <ElFormItem label="行号字段">
            <ElInput v-model="form.xmlLocationLine" placeholder="行号字段" />
          </ElFormItem>
          <ElFormItem label="列号字段">
            <ElInput v-model="form.xmlLocationColumn" placeholder="列号字段" />
          </ElFormItem>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
