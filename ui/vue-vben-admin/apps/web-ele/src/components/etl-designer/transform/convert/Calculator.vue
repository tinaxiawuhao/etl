<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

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

/** 计算函数行 */
interface CalcFunctionRow {
  /** 新字段名 */
  fieldName: null | string;
  /** 计算类型（Pentaho calc_desc 字符串） */
  calcType: null | string;
  /** 字段 A */
  fieldA: null | string;
  /** 字段 B */
  fieldB: null | string;
  /** 字段 C */
  fieldC: null | string;
  /** 值类型 */
  valueType: null | string;
  /** 长度 */
  valueLength: null | number;
  /** 精确度 */
  valuePrecision: null | number;
  /** 从结果中移除 */
  removedFromResult: boolean;
  /** 转换掩码 */
  conversionMask: null | string;
  /** 小数符号 */
  decimalSymbol: null | string;
  /** 分组符号 */
  groupingSymbol: null | string;
  /** 货币符号 */
  currencySymbol: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    calculations: [] as CalcFunctionRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { options: calcTypes } = useKettleOptions('calculator.calculation-types');
const { options: valueTypes } = useKettleOptions('value-meta.types');

function addCalculation() {
  form.calculations.push({
    fieldName: null,
    calcType: null,
    fieldA: null,
    fieldB: null,
    fieldC: null,
    valueType: 'Integer',
    valueLength: null,
    valuePrecision: null,
    removedFromResult: false,
    conversionMask: null,
    decimalSymbol: null,
    groupingSymbol: null,
    currencySymbol: null,
  });
}

function deleteCalculation(index: number) {
  form.calculations.splice(index, 1);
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
      <!-- 基础配置（步骤名称 + 计算函数列表） -->
      <ElTabPane label="基础配置" name="basic">
        <ElFormItem label="步骤名称" required>
          <ElInput v-model="form.name" placeholder="请输入步骤名称" />
        </ElFormItem>

        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addCalculation">
            添加
          </ElButton>
        </div>

        <ElTable
          :data="form.calculations"
          border
          empty-text="暂无计算字段，请点击添加"
          max-height="400"
          stripe
        >
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteCalculation($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="新字段" min-width="120">
            <template #default="{ row }">
              <ElInput
                v-model="row.fieldName"
                placeholder="输出字段名"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="计算" min-width="240">
            <template #default="{ row }">
              <ElSelect
                v-model="row.calcType"
                class="w-full"
                filterable
                placeholder="选择计算类型"
                size="small"
              >
                <ElOption
                  v-for="ct in calcTypes"
                  :key="ct.value"
                  :label="ct.label"
                  :value="ct.value"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段A" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.fieldA"
                allow-create
                class="w-full"
                clearable
                filterable
                placeholder="可选"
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
          <ElTableColumn label="字段B" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.fieldB"
                allow-create
                class="w-full"
                clearable
                filterable
                placeholder="可选"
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
          <ElTableColumn label="字段C" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.fieldC"
                allow-create
                class="w-full"
                clearable
                filterable
                placeholder="可选"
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
          <ElTableColumn label="值类型" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.valueType"
                class="w-full"
                filterable
                placeholder="类型"
                size="small"
              >
                <ElOption
                  v-for="vt in valueTypes"
                  :key="vt.value"
                  :label="vt.label"
                  :value="vt.value"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="长度" min-width="80">
            <template #default="{ row }">
              <ElInputNumber
                v-model="row.valueLength"
                :controls="false"
                :min="0"
                placeholder=""
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="精确度" min-width="80">
            <template #default="{ row }">
              <ElInputNumber
                v-model="row.valuePrecision"
                :controls="false"
                :min="0"
                placeholder=""
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="移除" min-width="80">
            <template #default="{ row }">
              <ElCheckbox v-model="row.removedFromResult" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="货币符号" min-width="120">
            <template #default="{ row }">
              <ElInput
                v-model="row.currencySymbol"
                placeholder="如 $ 或 €"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="转换掩码" min-width="130">
            <template #default="{ row }">
              <ElInput
                v-model="row.conversionMask"
                placeholder="格式掩码"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="小数符号" min-width="120">
            <template #default="{ row }">
              <ElInput
                v-model="row.decimalSymbol"
                placeholder="如 . 或 ,"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="分组符号" min-width="120">
            <template #default="{ row }">
              <ElInput
                v-model="row.groupingSymbol"
                placeholder="如 , 或 ."
                size="small"
              />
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
