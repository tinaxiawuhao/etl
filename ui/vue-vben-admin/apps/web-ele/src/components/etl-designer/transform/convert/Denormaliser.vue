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

interface GroupRow {
  field: null | string;
}

interface ParameterRow {
  accuracy: number;
  agg: null | string;
  category: string;
  currency: null | string;
  formatValue: null | string;
  groupBy: null | string;
  keyValue: null | string;
  lengthValue: number;
  nullIf: null | string;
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
    field: '',
    groups: [] as GroupRow[],
    parameters: [] as ParameterRow[],
    distribute: true,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: categories } = useKettleOptions('value-meta.types');
const { values: aggs } = useKettleOptions('denormaliser.aggregate-types');

function addGroup() {
  form.groups.push({ field: null });
}

function appendDiffGroup() {
  const existing = new Set(form.groups.map((g) => g.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.groups.push({ field });
    }
  }
}

function addAllGroup() {
  for (const field of sourceFields.value) {
    form.groups.push({ field });
  }
}

function clearAndAddGroup() {
  form.groups = [];
  addAllGroup();
}

function deleteGroup(index: number) {
  form.groups.splice(index, 1);
}

function addTarget() {
  form.parameters.push({
    target: null,
    source: null,
    keyValue: null,
    category: 'String',
    formatValue: null,
    lengthValue: -1,
    accuracy: -1,
    currency: null,
    groupBy: null,
    nullIf: null,
    agg: null,
  });
}

function appendDiffTarget() {
  const existing = new Set(form.parameters.map((p) => p.source));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({
        target: null,
        source: field,
        keyValue: null,
        category: 'String',
        formatValue: null,
        lengthValue: -1,
        accuracy: -1,
        currency: null,
        groupBy: null,
        nullIf: null,
        agg: null,
      });
    }
  }
}

function addAllTarget() {
  for (const field of sourceFields.value) {
    form.parameters.push({
      target: null,
      source: field,
      keyValue: null,
      category: 'String',
      formatValue: null,
      lengthValue: -1,
      accuracy: -1,
      currency: null,
      groupBy: null,
      nullIf: null,
      agg: null,
    });
  }
}

function clearAndAddTarget() {
  form.parameters = [];
  addAllTarget();
}

function deleteTarget(index: number) {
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
          <ElFormItem label="键字段">
            <ElSelect
              v-model="form.field"
              class="w-full"
              clearable
              filterable
              placeholder="请选择键字段"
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
          <div class="mb-2 flex justify-end">
            <ElDropdown
              size="small"
              split-button
              type="primary"
              @click="addGroup"
            >
              添加
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem @click="appendDiffGroup">
                    追加差异
                  </ElDropdownItem>
                  <ElDropdownItem @click="addAllGroup">
                    添加全部
                  </ElDropdownItem>
                  <ElDropdownItem @click="clearAndAddGroup">
                    清除并添加
                  </ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>

          <ElTable :data="form.groups" border max-height="300" stripe>
            <ElTableColumn label="操作" width="70">
              <template #default="{ $index }">
                <ElButton
                  link
                  size="small"
                  type="danger"
                  @click="deleteGroup($index)"
                >
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
            <ElTableColumn label="分组字段" min-width="200">
              <template #default="{ row }">
                <ElSelect
                  v-model="row.field"
                  class="w-full"
                  clearable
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
        </div>
      </ElTabPane>

      <!-- 字段映射 -->
      <ElTabPane label="字段映射" name="field">
        <div class="mb-2 flex justify-end">
          <ElDropdown
            size="small"
            split-button
            type="primary"
            @click="addTarget"
          >
            添加
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem @click="appendDiffTarget">
                  追加差异
                </ElDropdownItem>
                <ElDropdownItem @click="addAllTarget">
                  添加全部
                </ElDropdownItem>
                <ElDropdownItem @click="clearAndAddTarget">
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
                @click="deleteTarget($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="目标字段" min-width="110">
            <template #default="{ row }">
              <ElInput
                v-model="row.target"
                placeholder="目标字段"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="来源字段" min-width="120">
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
          <ElTableColumn label="键值" min-width="100">
            <template #default="{ row }">
              <ElInput v-model="row.keyValue" placeholder="键值" size="small" />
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
          <ElTableColumn label="格式" min-width="100">
            <template #default="{ row }">
              <ElInput
                v-model="row.formatValue"
                placeholder="格式"
                size="small"
              />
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
          <ElTableColumn label="分组" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="nullIf" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.nullIf" placeholder="nullIf" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="聚合" min-width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.agg"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption v-for="a in aggs" :key="a" :label="a" :value="a" />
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
