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
import { EMPTY_VALUE_OPTIONS } from '../../constants';

interface ParameterRow {
  accuracy: number;
  category: string;
  currency: null | string;
  decimal: null | string;
  emptyValue: null | string;
  formatValue: null | string;
  groupBy: null | string;
  lengthValue: number;
  removeBlank: null | string;
  source: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    target: null as null | string,
    lengthValue: 0,
    separator: '.',
    enclosure: '"',
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const { values: removeBlanks } = useKettleOptions('value-meta.trim-types');
const emptyValues = [...EMPTY_VALUE_OPTIONS];

function addParameter() {
  form.parameters.push({
    source: null,
    category: 'String',
    formatValue: null,
    lengthValue: -1,
    accuracy: -1,
    currency: null,
    decimal: null,
    groupBy: null,
    emptyValue: null,
    removeBlank: null,
  });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({
        source: field,
        category: 'String',
        formatValue: null,
        lengthValue: -1,
        accuracy: -1,
        currency: null,
        decimal: null,
        groupBy: null,
        emptyValue: null,
        removeBlank: null,
      });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({
      source: field,
      category: 'String',
      formatValue: null,
      lengthValue: -1,
      accuracy: -1,
      currency: null,
      decimal: null,
      groupBy: null,
      emptyValue: null,
      removeBlank: null,
    });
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
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="目标字段">
            <ElInput v-model="form.target" placeholder="请输入目标字段名" />
          </ElFormItem>
          <ElFormItem label="长度">
            <ElInputNumber
              v-model="form.lengthValue"
              :min="0"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="分隔符">
            <ElInput v-model="form.separator" placeholder="请输入分隔符" />
          </ElFormItem>
          <ElFormItem label="包围符">
            <ElInput v-model="form.enclosure" placeholder="请输入包围符" />
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 字段列表 -->
      <ElTabPane label="字段列表" name="parameter">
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
          <ElTableColumn label="来源字段" min-width="130">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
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
          <ElTableColumn label="格式" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.formatValue"
                class="w-full"
                clearable
                filterable
                placeholder="选择格式"
                size="small"
              >
                <ElOption
                  v-for="fmt in formats"
                  :key="fmt"
                  :label="fmt"
                  :value="fmt"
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
          <ElTableColumn label="货币" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.currency" placeholder="货币" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="小数" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.decimal" placeholder="小数" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="分组" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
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
          <ElTableColumn label="空值" min-width="80">
            <template #default="{ row }">
              <ElSelect
                v-model="row.emptyValue"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in emptyValues"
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
