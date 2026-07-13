<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElFormItem,
  ElInput,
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
  source: null | string;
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
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ source: null, target: null });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({ source: field, target: null });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({ source: field, target: null });
  }
}

function clearAndAddParameter() {
  form.parameters = [];
  addAllParameter();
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
          <ElFormItem class="col-span-2" label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
        </div>

        <div class="mt-2">
          <div class="mb-2 flex items-center justify-between">
            <span class="text-sm font-medium">字段映射</span>
            <ElDropdown
              size="small"
              split-button
              type="primary"
              @click="addParameter"
            >
              添加
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem @click="appendDiffParameter">
                    追加差异
                  </ElDropdownItem>
                  <ElDropdownItem @click="addAllParameter">
                    添加全部
                  </ElDropdownItem>
                  <ElDropdownItem @click="clearAndAddParameter">
                    清除并添加
                  </ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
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
            <ElTableColumn label="来源字段" min-width="180">
              <template #default="{ row }">
                <ElSelect
                  v-model="row.source"
                  allow-create
                  class="w-full"
                  filterable
                  placeholder="选择来源字段"
                  size="small"
                >
                  <ElOption
                    v-for="f in sourceFields"
                    :key="f"
                    :label="f"
                    :value="f"
                  />
                </ElSelect>
              </template>
            </ElTableColumn>
            <ElTableColumn label="目标字段" min-width="180">
              <template #default="{ row }">
                <ElSelect
                  v-model="row.target"
                  allow-create
                  class="w-full"
                  filterable
                  placeholder="选择目标字段"
                  size="small"
                >
                  <ElOption
                    v-for="f in sourceFields"
                    :key="f"
                    :label="f"
                    :value="f"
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
