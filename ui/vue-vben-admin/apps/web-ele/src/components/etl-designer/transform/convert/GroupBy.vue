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

/** 分组字段行 */
interface GroupFieldRow {
  field: null | string;
}

/** 聚合字段行 */
interface AggregateRow {
  /** 聚合后的输出字段名 */
  name: null | string;
  /** 聚合类型 */
  aggregateType: null | string;
  /** 被聚合的来源字段 */
  subject: null | string;
  /** 额外值字段（部分聚合类型需要） */
  valueField: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    giveBackRow: false,
    passAllRows: false,
    prefix: 'grp',
    addLineNr: false,
    lineNrFieldname: '',
    groupFields: [] as GroupFieldRow[],
    aggregateFields: [] as AggregateRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { options: aggregateTypes } = useKettleOptions(
  'group-by.aggregate-types',
);

function addGroupField() {
  form.groupFields.push({ field: null });
}

function deleteGroupField(index: number) {
  form.groupFields.splice(index, 1);
}

function addAggregateField() {
  form.aggregateFields.push({
    name: null,
    aggregateType: null,
    subject: null,
    valueField: null,
  });
}

function deleteAggregateField(index: number) {
  form.aggregateFields.splice(index, 1);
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
      <!-- 基础配置 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="临时文件前缀">
            <ElInput
              v-model="form.prefix"
              :disabled="!form.passAllRows"
              placeholder="grp"
            />
          </ElFormItem>
          <ElFormItem label="行号列名">
            <ElInput
              v-model="form.lineNrFieldname"
              :disabled="!form.passAllRows || !form.addLineNr"
              placeholder="请输入行号列名"
            />
          </ElFormItem>
        </div>
        <div>
          <ElCheckbox v-model="form.passAllRows"> 包括所有的行 </ElCheckbox>
          <ElCheckbox v-model="form.giveBackRow"> 总返回一个结果行 </ElCheckbox>
          <ElCheckbox v-model="form.addLineNr">
            添加行号，每组重新开始
          </ElCheckbox>
        </div>
      </ElTabPane>

      <!-- 分组字段 -->
      <ElTabPane label="分组字段" name="groupFields">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addGroupField">
            添加
          </ElButton>
        </div>

        <ElTable
          :data="form.groupFields"
          border
          empty-text="暂无分组字段，请点击添加"
          max-height="400"
          stripe
        >
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteGroupField($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="分组字段" min-width="200">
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
                  v-for="f in sourceFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- 聚合 -->
      <ElTabPane label="聚合" name="aggregateFields">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addAggregateField">
            添加
          </ElButton>
        </div>

        <ElTable
          :data="form.aggregateFields"
          border
          empty-text="暂无聚合，请点击添加"
          max-height="400"
          stripe
        >
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteAggregateField($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="名称" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.name"
                placeholder="聚合后的字段名"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="类型" min-width="160">
            <template #default="{ row }">
              <ElSelect
                v-model="row.aggregateType"
                class="w-full"
                filterable
                placeholder="选择聚合类型"
                size="small"
              >
                <ElOption
                  v-for="agg in aggregateTypes"
                  :key="agg.value"
                  :label="agg.label"
                  :value="agg.value"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="Subject" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.subject"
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
          <ElTableColumn label="值" min-width="130">
            <template #default="{ row }">
              <ElSelect
                v-model="row.valueField"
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
