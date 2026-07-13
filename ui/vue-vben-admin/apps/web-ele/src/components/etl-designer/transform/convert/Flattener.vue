<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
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
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  target: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    field: '',
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ target: null });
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
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- 基础信息 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="扁平化字段">
            <ElSelect
              v-model="form.field"
              class="w-full"
              clearable
              filterable
              placeholder="请选择扁平化字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>
        </div>

        <div class="mt-2">
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-medium">目标字段列表</span>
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
            <ElTableColumn label="目标字段" min-width="200">
              <template #default="{ row }">
                <ElInput
                  v-model="row.target"
                  placeholder="请输入目标字段名"
                  size="small"
                />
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
