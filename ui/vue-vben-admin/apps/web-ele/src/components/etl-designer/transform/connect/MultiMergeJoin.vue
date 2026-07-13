<script lang="ts" setup>
import type { StepNode } from '../../types';
import { computed, toRef } from 'vue';
import { ElFormItem, ElInput, ElOption, ElSelect } from 'element-plus';
import {
  useFormHydration,
  useKettleOptions,
  useSourceFields,
} from '../../composables';
import { useStepFieldPreviewContext } from '../../composables/stepFieldContext';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();
const fieldPreview = useStepFieldPreviewContext();

const form = useFormHydration(
  {
    name: '',
    inputStep: {} as Record<string, string>,
    inputStepLabel: {} as Record<string, string>,
    joinKey: {} as Record<string, string[]>,
    joinType: 'INNER',
  },
  toRef(props, 'formData'),
  {
    onHydrated: () => {
      if (!form.inputStep || typeof form.inputStep !== 'object')
        form.inputStep = {};
      if (!form.inputStepLabel || typeof form.inputStepLabel !== 'object')
        form.inputStepLabel = {};
      if (!form.joinKey || typeof form.joinKey !== 'object')
        form.joinKey = {};
    },
  },
);

const { sourceFields: _sourceFields, previousStepOptions } = useSourceFields(
  toRef(props, 'previousSteps'),
);

const { values: joinTypes } = useKettleOptions('multi-merge-join.types');

const sourceFieldsMap = computed<Record<string, string[]>>(() => {
  if (!fieldPreview?.loaded.value) return {};
  return Object.fromEntries(
    Object.entries(fieldPreview.fieldsByStep.value).map(([id, step]) => [
      id,
      step.error ? [] : step.outputFields,
    ]),
  );
});

function onInputStepChange(stepValue: string | number, val: string) {
  if (!form.inputStep || typeof form.inputStep !== 'object') {
    form.inputStep = {};
  }
  form.inputStep[String(stepValue)] = val;
}

function onJoinKeyChange(stepValue: string | number, val: string[]) {
  if (!form.joinKey || typeof form.joinKey !== 'object') {
    form.joinKey = {};
  }
  form.joinKey[String(stepValue)] = val;
}

function submitForm() {
  const validKeys = new Set(
    previousStepOptions.value.map((s) => String(s.value)),
  );
  const cleanedInputStep: Record<string, string> = {};
  const cleanedInputStepLabel: Record<string, string> = {};
  const cleanedJoinKey: Record<string, string[]> = {};
  for (const key of validKeys) {
    if (form.inputStep[key]) {
      cleanedInputStep[key] = form.inputStep[key];
      const matched = previousStepOptions.value.find(
        (s) => String(s.value) === key,
      );
      cleanedInputStepLabel[key] = matched?.label ?? '';
      cleanedJoinKey[key] = form.joinKey[key] ?? [];
    }
  }
  form.inputStep = cleanedInputStep;
  form.inputStepLabel = cleanedInputStepLabel;
  form.joinKey = cleanedJoinKey;
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div>
    <div class="grid grid-cols-2 gap-x-4">
      <ElFormItem label="名称">
        <ElInput v-model="form.name" placeholder="请输入名称" />
      </ElFormItem>
      <ElFormItem label="连接类型">
        <ElSelect
          v-model="form.joinType"
          clearable
          class="w-full"
          placeholder="选择连接类型"
        >
          <ElOption v-for="jt in joinTypes" :key="jt" :label="jt" :value="jt" />
        </ElSelect>
      </ElFormItem>
    </div>

    <div
      v-for="(step, i) in previousStepOptions"
      :key="step.value"
      class="mt-2 border-t border-gray-200 pt-3"
    >
      <div class="mb-2 text-sm font-medium">步骤 {{ i + 1 }}</div>
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="输入步骤">
          <ElSelect
            :model-value="form.inputStep?.[String(step.value)]"
            clearable
            class="w-full"
            filterable
            placeholder="选择步骤"
            @update:model-value="(val: string) => onInputStepChange(step.value, val)"
          >
            <ElOption
              v-for="s in previousStepOptions"
              :key="s.value"
              :label="s.label"
              :value="String(s.value)"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="连接键">
          <ElSelect
            :model-value="form.joinKey?.[String(step.value)]"
            clearable
            class="w-full"
            filterable
            multiple
            placeholder="选择连接键"
            @update:model-value="(val: string[]) => onJoinKeyChange(step.value, val)"
          >
            <ElOption
              v-for="f in sourceFieldsMap[String(step.value)] || []"
              :key="f"
              :label="f"
              :value="f"
            />
          </ElSelect>
        </ElFormItem>
      </div>
    </div>
  </div>
</template>
