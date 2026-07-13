<script lang="ts" setup>
import type { ShellContext, StepNode } from '../../types';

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
  ElMessage,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import CodeEditor from '../../base/CodeEditor.vue';
import DatasourceSelect from '../../base/DatasourceSelect.vue';
import {
  useDatasource,
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    datasource: undefined as number | undefined,
    sql: '',
    outerJoin: false,
    variableReplacementActive: false,
    returnRows: 0,
    distribute: true,
    parameters: [] as Array<{ category: null | string; field: null | string }>,
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const { datasourceOptions } = useDatasource(toRef(props, 'shellContext'));

const { values: categories } = useKettleOptions('value-meta.types');

function addParameter() {
  form.parameters.push({ field: null, category: null });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({ field, category: null });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({ field, category: null });
  }
}

function clearAndAddParameter() {
  form.parameters = [];
  addAllParameter();
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

function validateForm(): boolean {
  if (!form.name?.trim()) {
    ElMessage.warning('请填写名称');
    return false;
  }
  if (!form.datasource) {
    ElMessage.warning('请选择数据源');
    return false;
  }
  if (!form.sql?.trim()) {
    ElMessage.warning('请填写 SQL');
    return false;
  }
  return true;
}

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm, validateForm });
</script>

<template>
  <div class="w-full">
    <ElTabs class="step-tabs" model-value="basic">
      <ElTabPane label="基础配置" name="basic">
        <div>
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>
          <div class="grid grid-cols-2 gap-x-4">
            <ElFormItem label="数据源">
              <DatasourceSelect
                v-model="form.datasource"
                :options="datasourceOptions"
              />
            </ElFormItem>
            <ElFormItem label="返回行数">
              <ElInputNumber
                v-model="form.returnRows"
                :min="0"
                class="!w-full"
              />
            </ElFormItem>
          </div>

          <ElFormItem label="SQL">
            <CodeEditor
              v-model="form.sql"
              class="w-full"
              language="sql"
              max-height="200px"
              min-height="100px"
              placeholder="请输入SQL"
            />
          </ElFormItem>

          <div>
            <div class="flex items-start gap-x-4">
              <div class="min-w-0 flex-1">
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
                  <ElTableColumn label="字段" min-width="150">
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
                  <ElTableColumn label="类型" min-width="120">
                    <template #default="{ row }">
                      <ElSelect
                        v-model="row.category"
                        class="w-full"
                        filterable
                        placeholder="选择类型"
                        size="small"
                      >
                        <ElOption
                          v-for="c in categories"
                          :key="c"
                          :label="c"
                          :value="c"
                        />
                      </ElSelect>
                    </template>
                  </ElTableColumn>
                </ElTable>
              </div>
              <div class="flex shrink-0 flex-col gap-y-2 pt-6">
                <ElCheckbox v-model="form.outerJoin">外连接</ElCheckbox>
                <ElCheckbox v-model="form.variableReplacementActive">
                  变量替换
                </ElCheckbox>
              </div>
            </div>
          </div>
        </div>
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
  </div>
</template>
