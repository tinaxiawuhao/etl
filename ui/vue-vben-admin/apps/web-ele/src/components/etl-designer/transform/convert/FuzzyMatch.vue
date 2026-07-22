<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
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
    mainStreamField: '',
    lookupField: '',
    outputMatchField: 'match',
    outputValueField: 'match_value',
    getCloserValue: false,
    caseSensitive: false,
    minimalValue: '',
    maximalValue: '',
    separator: '',
    algorithmType: 'Levenshtein',
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const algorithmOptions = [
  'Levenshtein', 'DamerauLevenshtein', 'NeedlemanWunsch',
  'Jaro', 'JaroWinkler', 'PairSimilarity',
  'Metaphone', 'DoubleMetaphone', 'SoundEx',
  'RefinedSoundEx',
];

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
          <ElFormItem label="主流字段">
            <ElSelect v-model="form.mainStreamField" filterable class="w-full" placeholder="选择字段">
              <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="查找字段">
            <ElSelect v-model="form.lookupField" filterable class="w-full" placeholder="选择字段">
              <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="匹配算法">
            <ElSelect v-model="form.algorithmType" filterable class="w-full">
              <ElOption v-for="a in algorithmOptions" :key="a" :label="a" :value="a" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="匹配结果字段">
            <ElInput v-model="form.outputMatchField" placeholder="match" />
          </ElFormItem>
          <ElFormItem label="匹配值字段">
            <ElInput v-model="form.outputValueField" placeholder="match_value" />
          </ElFormItem>
          <ElFormItem label="最小相似度">
            <ElInput v-model="form.minimalValue" placeholder="最小值" />
          </ElFormItem>
          <ElFormItem label="最大相似度">
            <ElInput v-model="form.maximalValue" placeholder="最大值" />
          </ElFormItem>
          <ElFormItem label="并行数">
            <ElInputNumber v-model="form.parallel" :max="100" :min="1" />
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.getCloserValue">获取最接近的值</ElCheckbox>
          <ElCheckbox v-model="form.caseSensitive">区分大小写</ElCheckbox>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
