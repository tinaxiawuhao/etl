<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, toRef } from 'vue';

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

import {
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface CaseRow {
  step: string;
  value: string;
}

interface Props {
  formData?: Record<string, any>;
  nextSteps?: StepNode[];
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    field: '',
    useStringIn: false,
    category: '',
    mask: '',
    decimalSymbol: '',
    groupBy: '',
    nextStep: '',
    cases: [] as CaseRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');

/** 下游步骤选项 */
const nextStepOptions = computed(() => {
  const steps = props.nextSteps;
  if (!steps || steps.length === 0) return [];
  return steps.map((step) => ({
    label: step.title,
    value: step.value ?? step.title,
  }));
});

function addCase() {
  form.cases.push({ value: '', step: '' });
}

function deleteCase(index: number) {
  form.cases.splice(index, 1);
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
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- 基础信息 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="切换字段">
            <ElSelect
              v-model="form.field"
              allow-create
              class="w-full"
              clearable
              filterable
              placeholder="请选择切换字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="Case值数据类型">
            <ElSelect
              v-model="form.category"
              class="w-full"
              clearable
              placeholder="选择数据类型"
            >
              <ElOption
                v-for="cat in categories"
                :key="cat"
                :label="cat"
                :value="cat"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="Case值转换掩码">
            <ElInput v-model="form.mask" placeholder="请输入转换掩码" />
          </ElFormItem>
          <ElFormItem label="Case值小数符号">
            <ElInput
              v-model="form.decimalSymbol"
              placeholder="请输入小数符号"
            />
          </ElFormItem>
          <ElFormItem label="Case值分组符号">
            <ElInput v-model="form.groupBy" placeholder="请输入分组符号" />
          </ElFormItem>
          <ElFormItem label="默认目标步骤">
            <ElSelect
              v-model="form.nextStep"
              class="w-full"
              clearable
              filterable
              placeholder="选择目标步骤"
            >
              <ElOption
                v-for="opt in nextStepOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="附加配置">
            <ElCheckbox v-model="form.useStringIn">
              使用字符串包含比较
            </ElCheckbox>
          </ElFormItem>
        </div>

        <div class="mt-2">
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-medium">条件映射</span>
            <ElButton size="small" type="primary" @click="addCase">
              添加
            </ElButton>
          </div>

          <ElTable :data="form.cases" border max-height="300" stripe>
            <ElTableColumn label="操作" width="70">
              <template #default="{ $index }">
                <ElButton
                  link
                  size="small"
                  type="danger"
                  @click="deleteCase($index)"
                >
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
            <ElTableColumn label="值" min-width="150">
              <template #default="{ row }">
                <ElInput
                  v-model="row.value"
                  placeholder="请输入匹配值"
                  size="small"
                />
              </template>
            </ElTableColumn>
            <ElTableColumn label="目标步骤" min-width="180">
              <template #default="{ row }">
                <ElSelect
                  v-model="row.step"
                  class="w-full"
                  clearable
                  filterable
                  placeholder="选择目标步骤"
                  size="small"
                >
                  <ElOption
                    v-for="opt in nextStepOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </ElSelect>
              </template>
            </ElTableColumn>
          </ElTable>
        </div>
      </ElTabPane>

      <!-- 运行参数 -->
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
  </div>
</template>
