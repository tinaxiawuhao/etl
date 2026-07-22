<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import CodeEditor from '../../base/CodeEditor.vue';
import { useFormHydration } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    script: '',
    matcher: '',
    resultFieldName: 'result',
    useVariableInterpolation: false,
    allowCaptureGroups: false,
    replaceFields: false,
    caseInsensitive: true,
    comment: false,
    dotAll: false,
    multiline: true,
    unicode: false,
    unixLineEndings: false,
    canonicalEquality: false,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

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
            <ElInput v-model="form.resultFieldName" placeholder="result" />
          </ElFormItem>
          <ElFormItem label="捕获组字段">
            <ElInput v-model="form.matcher" placeholder="捕获组输出字段名（逗号分隔）" />
          </ElFormItem>
          <ElFormItem label="并行数">
            <ElInputNumber v-model="form.parallel" :max="100" :min="1" />
          </ElFormItem>
        </div>
        <ElFormItem label="正则表达式">
          <CodeEditor
            v-model="form.script"
            class="h-[120px] w-full"
            language="text"
            max-height="120px"
            min-height="60px"
            placeholder="\d{4}-\d{2}-\d{2}"
          />
        </ElFormItem>
      </ElTabPane>

      <ElTabPane label="正则选项" name="flags">
        <div class="flex flex-wrap gap-4">
          <ElCheckbox v-model="form.caseInsensitive">忽略大小写 (?i)</ElCheckbox>
          <ElCheckbox v-model="form.multiline">多行模式 (?m)</ElCheckbox>
          <ElCheckbox v-model="form.dotAll">DotAll 模式 (?s)</ElCheckbox>
          <ElCheckbox v-model="form.unicode">Unicode (?u)</ElCheckbox>
          <ElCheckbox v-model="form.comment">注释模式 (?x)</ElCheckbox>
          <ElCheckbox v-model="form.unixLineEndings">Unix 行尾</ElCheckbox>
          <ElCheckbox v-model="form.canonicalEquality">规范等价</ElCheckbox>
          <ElCheckbox v-model="form.useVariableInterpolation">变量插值</ElCheckbox>
          <ElCheckbox v-model="form.allowCaptureGroups">允许捕获组</ElCheckbox>
          <ElCheckbox v-model="form.replaceFields">替换原字段</ElCheckbox>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
