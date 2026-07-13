<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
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

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    printHeader: true,
    useLimitRows: false,
    limitRows: 0,
    level: 3,
    logs: '',
    parameters: [] as Array<{ field: null | string }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { options: logLevels } = useKettleOptions('logging.levels');

function addParameter() {
  form.parameters.push({ field: null });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({ field });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({ field });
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
  <ElTabs model-value="basic">
    <ElTabPane label="基础配置" name="basic">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="名称">
          <ElInput v-model="form.name" placeholder="请输入名称" />
        </ElFormItem>

        <ElFormItem class="flex-1" label="日志级别">
          <ElSelect v-model="form.level" class="w-full">
            <ElOption
              v-for="item in logLevels"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem class="flex-1" label="打印行数">
          <ElInputNumber v-model="form.limitRows" :min="0" class="!w-full" />
        </ElFormItem>
        <ElFormItem label="打印设置">
          <ElCheckbox v-model="form.printHeader">打印表头</ElCheckbox>
          <ElCheckbox v-model="form.useLimitRows">限制打印行数</ElCheckbox>
        </ElFormItem>
      </div>
      <ElFormItem label="日志内容">
        <ElInput
          v-model="form.logs"
          :rows="12"
          placeholder="请输入日志内容"
          type="textarea"
        />
      </ElFormItem>
    </ElTabPane>
    <ElTabPane label="输出字段" name="fields">
      <div class="mb-2 flex justify-end">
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
        <ElTableColumn label="字段">
          <template #default="{ row }">
            <ElSelect
              v-model="row.field"
              allow-create
              class="w-full"
              filterable
              placeholder="选择字段"
              size="small"
            >
              <ElOption
                v-for="field in sourceFields"
                :key="field"
                :label="field"
                :value="field"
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
