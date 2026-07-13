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
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  accuracy: number;
  category: string;
  currency: string | null;
  decimal: string | null;
  emptyValue: string | null;
  field: string | null;
  formatValue: string | null;
  groupBy: string | null;
  lengthValue: number;
  newId: string | null;
  nullIf: string | null;
  removeBlank: string | null;
  removeId: string | null;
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
    delimiter: ',',
    enclosure: '',
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');
const removeIds = ['Y', 'N'];
const { values: removeBlanks } = useKettleOptions('value-meta.trim-types');

function addParameter() {
  form.parameters.push({
    field: null,
    newId: null,
    removeId: null,
    category: 'String',
    lengthValue: -1,
    accuracy: -1,
    formatValue: null,
    groupBy: null,
    decimal: null,
    currency: null,
    nullIf: null,
    emptyValue: null,
    removeBlank: null,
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
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- 基础信息 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="拆分字段">
            <ElSelect
              v-model="form.field"
              class="w-full"
              clearable
              filterable
              placeholder="请选择拆分字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="分隔符">
            <ElInput v-model="form.delimiter" placeholder="请输入分隔符" />
          </ElFormItem>
          <ElFormItem label="包围符">
            <ElInput v-model="form.enclosure" placeholder="请输入包围符" />
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 字段列表 -->
      <ElTabPane label="字段列表" name="field">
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
          <ElTableColumn label="名称" min-width="100">
            <template #default="{ row }">
              <ElInput v-model="row.field" placeholder="名称" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="ID" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.newId" placeholder="ID" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="移除ID" min-width="90">
            <template #default="{ row }">
              <ElSelect
                v-model="row.removeId"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in removeIds"
                  :key="opt"
                  :label="opt"
                  :value="opt"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="类型" min-width="110">
            <template #default="{ row }">
              <ElSelect
                v-model="row.category"
                class="w-full"
                placeholder="选择类型"
                size="small"
              >
                <ElOption
                  v-for="cat in categories"
                  :key="cat"
                  :label="cat"
                  :value="cat"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="长度" min-width="80">
            <template #default="{ row }">
              <ElInputNumber
                v-model="row.lengthValue"
                controls-position="right"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="精度" min-width="80">
            <template #default="{ row }">
              <ElInputNumber
                v-model="row.accuracy"
                controls-position="right"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="格式" min-width="100">
            <template #default="{ row }">
              <ElInput
                v-model="row.formatValue"
                placeholder="格式"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="分组" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="小数" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.decimal" placeholder="小数" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="货币" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.currency" placeholder="货币" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="nullIf" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.nullIf" placeholder="nullIf" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="空值" min-width="80">
            <template #default="{ row }">
              <ElInput
                v-model="row.emptyValue"
                placeholder="空值"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="去除空格" min-width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.removeBlank"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in removeBlanks"
                  :key="opt"
                  :label="opt"
                  :value="opt"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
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
