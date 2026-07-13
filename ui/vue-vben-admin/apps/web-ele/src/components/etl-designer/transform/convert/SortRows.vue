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
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface ParameterRow {
  asc: null | string;
  caseSensitive: null | string;
  collatorStrength: null | number | string;
  field: null | string;
  preSorted: null | string;
  sortBasedOnLocale: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    cacheSize: '1000000',
    freeMemory: '50',
    compressTempFile: false,
    passUniqueRow: false,
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const yesOrNo = ['Y', 'N'];
const collatorStrengthOptions = [0, 1, 2, 3];

function addParameter() {
  form.parameters.push({
    field: null,
    asc: null,
    caseSensitive: null,
    sortBasedOnLocale: null,
    collatorStrength: null,
    preSorted: null,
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
          <ElFormItem label="缓存大小">
            <ElInput v-model="form.cacheSize" placeholder="请输入缓存大小" />
          </ElFormItem>
          <ElFormItem label="可用内存(%)">
            <ElInput
              v-model="form.freeMemory"
              placeholder="请输入可用内存百分比"
            />
          </ElFormItem>
          <ElFormItem label="附加配置">
            <ElCheckbox v-model="form.compressTempFile">
              压缩临时文件
            </ElCheckbox>
            <ElCheckbox v-model="form.passUniqueRow"> 仅传递唯一行 </ElCheckbox>
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 字段列表 -->
      <ElTabPane label="排序字段" name="field">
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
          <ElTableColumn label="来源字段" min-width="130">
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
          <ElTableColumn label="升序" min-width="90">
            <template #default="{ row }">
              <ElSelect
                v-model="row.asc"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in yesOrNo"
                  :key="opt"
                  :label="opt"
                  :value="opt"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="区分大小写" min-width="110">
            <template #default="{ row }">
              <ElSelect
                v-model="row.caseSensitive"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in yesOrNo"
                  :key="opt"
                  :label="opt"
                  :value="opt"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="基于区域排序" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.sortBasedOnLocale"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in yesOrNo"
                  :key="opt"
                  :label="opt"
                  :value="opt"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="排序强度" min-width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.collatorStrength"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in collatorStrengthOptions"
                  :key="opt"
                  :label="String(opt)"
                  :value="opt"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="预排序" min-width="90">
            <template #default="{ row }">
              <ElSelect
                v-model="row.preSorted"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="opt in yesOrNo"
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
