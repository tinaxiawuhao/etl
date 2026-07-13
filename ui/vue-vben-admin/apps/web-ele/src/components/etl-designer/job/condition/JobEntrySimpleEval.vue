<script lang="ts" setup>
import { computed, toRef, watch } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
} from 'element-plus';

import type { StepNode } from '../../types';

import {
  isFormHydrating,
  useFormHydration,
  useKettleOptions,
  useSourceFields,
} from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    mode: 'variable',
    fieldName: '',
    variableName: '',
    category: '',
    success: false,
    condition: '',
    value: '',
    min: '',
    max: '',
    parallel: false,
  },
  toRef(props, 'formData'),
);
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

// ── 选项数据 ────────────────────────────────────────────────────────────────

const { options: modes } = useKettleOptions('job-simple-eval.value-types');
const { options: categories } = useKettleOptions('job-simple-eval.field-types');
const { options: stringConditions } = useKettleOptions(
  'job-simple-eval.string-conditions',
);
const { options: numberConditions } = useKettleOptions(
  'job-simple-eval.number-conditions',
);
const { options: booleanConditions } = useKettleOptions(
  'job-simple-eval.boolean-conditions',
);
const conditions = computed(() => {
  if (form.category === 'string') return stringConditions.value;
  if (form.category === 'number' || form.category === 'datetime') {
    return numberConditions.value;
  }
  return booleanConditions.value;
});

// 首次运行标志：防止表单回填时 category watcher 误清空 condition
let isFirstRun = true;

// ── 监听 category 变化更新条件列表 ──────────────────────────────────────────

watch(
  () => form.category,
  () => {
    // 首次运行（含表单回填期间）不重置 condition，避免清空已恢复的值
    if (isFirstRun) {
      isFirstRun = false;
    } else if (!isFormHydrating()) {
      form.condition = '';
    }
  },
);

// ── 提交 ────────────────────────────────────────────────────────────────────

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="grid w-full grid-cols-2 gap-x-4">
    <ElFormItem label="步骤名称" required>
      <ElInput v-model="form.name" placeholder="请输入步骤名称" />
    </ElFormItem>

    <ElFormItem label="评估">
      <ElSelect v-model="form.mode" placeholder="请选择评估方式">
        <ElOption
          v-for="item in modes"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </ElSelect>
    </ElFormItem>

    <ElFormItem v-show="form.mode === 'field'" label="字段名">
      <ElSelect
        v-model="form.fieldName"
        allow-create
        class="w-full"
        filterable
        placeholder="选择上一步结果字段"
      >
        <ElOption
          v-for="field in sourceFields"
          :key="field"
          :label="field"
          :value="field"
        />
      </ElSelect>
    </ElFormItem>

    <ElFormItem v-show="form.mode === 'variable'" label="变量名">
      <ElInput v-model="form.variableName" placeholder="请输入变量名" />
    </ElFormItem>

    <ElFormItem label="类别">
      <ElSelect v-model="form.category" placeholder="请选择类别">
        <ElOption
          v-for="cat in categories"
          :key="cat.value"
          :label="cat.label"
          :value="cat.value"
        />
      </ElSelect>
    </ElFormItem>

    <ElFormItem label="成功条件">
      <ElSelect v-model="form.condition" placeholder="请选择条件">
        <ElOption
          v-for="cond in conditions"
          :key="cond.value"
          :label="cond.label"
          :value="cond.value"
        />
      </ElSelect>
    </ElFormItem>

    <ElFormItem
      v-show="form.condition !== 'between' && form.category !== 'boolean'"
      label="成功值"
    >
      <ElInput v-model="form.value" placeholder="请输入值" />
    </ElFormItem>

    <ElFormItem v-show="form.condition === 'between'" label="最小值">
      <ElInput v-model="form.min" placeholder="请输入最小值" />
    </ElFormItem>

    <ElFormItem v-show="form.condition === 'between'" label="最大值">
      <ElInput v-model="form.max" placeholder="请输入最大值" />
    </ElFormItem>

    <div class="col-span-full my-3 flex flex-wrap gap-x-4 gap-y-2">
      <ElCheckbox v-show="form.mode === 'variable'" v-model="form.success">
        变量成功时
      </ElCheckbox>
      <ElCheckbox v-model="form.parallel">并行执行</ElCheckbox>
    </div>
  </div>
</template>
