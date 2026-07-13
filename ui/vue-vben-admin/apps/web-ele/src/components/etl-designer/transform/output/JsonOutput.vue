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
  useStorageHint,
} from '../../composables';

interface ParameterRow {
  element: string | null;
  field: string | null;
}

interface Props {
  formData?: Record<string, any>;
  nextSteps?: StepNode[];
  previousSteps?: StepNode[];
  shellContext?: any;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    targetMode: '0',
    jsonName: 'data',
    rowNumber: 0,
    outputValue: 'outputValue',
    compatibleMode: false,
    filename: '',
    append: false,
    makeDir: false,
    suffix: 'js',
    servlet: false,
    appendDate: false,
    addendTime: false,
    parameters: [] as ParameterRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const storageHint = useStorageHint(toRef(props, 'shellContext'));

const { options: targetModes } = useKettleOptions(
  'json-output.operation-types',
);

// --- Parameter CRUD ---
function addParameter() {
  form.parameters.push({ field: null, element: null });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({ field, element: field });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({ field, element: field });
  }
}

function clearAndAddParameter() {
  form.parameters = [];
  addAllParameter();
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

// --- Submit ---
function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div>
    <ElTabs model-value="basic">
      <!-- Basic tab -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>

          <ElFormItem label="输出方式">
            <ElSelect
              v-model="form.targetMode"
              class="w-full"
              clearable
              @clear="form.targetMode = '0'"
            >
              <ElOption
                v-for="m in targetModes"
                :key="m.value"
                :label="m.label"
                :value="m.value"
              />
            </ElSelect>
          </ElFormItem>

          <ElFormItem label="JSON块名称">
            <ElInput v-model="form.jsonName" placeholder="JSON块名称" />
          </ElFormItem>

          <ElFormItem label="块行数">
            <ElInputNumber v-model="form.rowNumber" :min="0" class="!w-full" />
          </ElFormItem>

          <ElFormItem label="输出值">
            <ElInput
              v-model="form.outputValue"
              :disabled="form.targetMode === '1'"
              placeholder="输出值字段名"
            />
          </ElFormItem>

          <ElFormItem label="文件名">
            <ElInput
              v-model="form.filename"
              :disabled="form.targetMode === '0'"
              placeholder="文件名"
            />
            <p
              v-if="storageHint && form.targetMode !== '0'"
              class="mt-1 text-xs text-gray-400"
            >
              存储路径：服务器/{{ storageHint
              }}{{ form.filename || '文件名' }}.{{ form.suffix || 'js' }}
            </p>
          </ElFormItem>

          <ElFormItem label="后缀">
            <ElInput
              v-model="form.suffix"
              :disabled="form.targetMode === '0'"
              placeholder="文件后缀"
            />
          </ElFormItem>

          <div class="col-span-full flex flex-wrap gap-6">
            <ElCheckbox v-model="form.compatibleMode">兼容模式</ElCheckbox>
            <ElCheckbox v-model="form.append">追加</ElCheckbox>
            <ElCheckbox v-model="form.makeDir">不创建目录</ElCheckbox>
            <ElCheckbox v-model="form.servlet">通过输出Servlet传递</ElCheckbox>
            <ElCheckbox v-model="form.appendDate">文件名包含日期</ElCheckbox>
            <ElCheckbox v-model="form.addendTime">文件名包含时间</ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- Field mapping tab -->
      <ElTabPane label="输出字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElDropdown
            split-button
            type="primary"
            size="small"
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

          <ElTableColumn label="源字段" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.field"
                allow-create
                class="w-full"
                filterable
                placeholder="选择源字段"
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

          <ElTableColumn label="JSON元素" min-width="140">
            <template #default="{ row }">
              <ElInput
                v-model="row.element"
                placeholder="JSON元素名"
                size="small"
              />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- Running config tab -->
      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber
            v-model="form.parallel"
            :disabled="forbiddenParallel"
            :min="1"
            :max="100"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
