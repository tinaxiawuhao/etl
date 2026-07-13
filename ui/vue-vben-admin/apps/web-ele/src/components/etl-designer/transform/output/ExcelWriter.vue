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
  category: string | null;
  field: string | null;
  formula: string | null;
  format: string | null;
  headerStyle: string | null;
  link: string | null;
  style: string | null;
  title: string | null;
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
    rowNumber: 0,
    suffix: 'xls',
    filename: '',
    dateFormat: '',
    fileOutputMode: 'new',
    useDateFormat: false,
    useStream: false,
    useStepInfoSuffix: false,
    useDateSuffix: false,
    useTimeSuffix: false,
    generateMode: false,
    nameInResult: false,
    sheetName: 'Sheet1',
    sheetOutputMode: 'new',
    asActiveSheet: true,
    startPoint: 'A1',
    cellOutputMode: 'overwrite',
    deleteLines: 0,
    emptyLines: 0,
    useHeader: true,
    useFooter: false,
    autoSize: false,
    recalculate: false,
    keepStyle: false,
    append: false,
    deleteHeader: false,
    parameters: [] as ParameterRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));
const storageHint = useStorageHint(toRef(props, 'shellContext'));

const { values: categories } = useKettleOptions('value-meta.types');
const { values: dateFormats } = useKettleOptions('conversion.date-formats');
const { values: fieldFormats } = useKettleOptions(
  'excel-writer.builtin-formats',
);
const { options: existingTargetModes } = useKettleOptions(
  'excel-writer.existing-target-modes',
);
const { options: rowWritingMethods } = useKettleOptions(
  'excel-writer.row-writing-methods',
);

const suffixes = [
  { value: 'xls', label: 'xls [Excel 97 and above]' },
  { value: 'xlsx', label: 'xlsx [Excel 2007 and above]' },
];

const formulas = ['Y', 'N'];

// --- Parameter CRUD ---
function addParameter() {
  form.parameters.push({
    field: null,
    category: null,
    format: null,
    style: null,
    title: null,
    headerStyle: null,
    formula: null,
    link: null,
  });
}

function appendDiffParameter() {
  const existing = new Set(form.parameters.map((p) => p.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.parameters.push({
        field,
        category: null,
        format: null,
        style: null,
        title: field,
        headerStyle: null,
        formula: null,
        link: null,
      });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.parameters.push({
      field,
      category: null,
      format: null,
      style: null,
      title: field,
      headerStyle: null,
      formula: null,
      link: null,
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
  <ElTabs model-value="basic">
    <!-- Basic tab -->
    <ElTabPane label="基础配置" name="basic">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="名称">
          <ElInput v-model="form.name" placeholder="请输入名称" />
        </ElFormItem>

        <ElFormItem label="文件名">
          <ElInput v-model="form.filename" placeholder="文件名" />
          <p v-if="storageHint" class="mt-1 text-xs text-gray-400">
            存储路径：服务器/{{ storageHint }}{{ form.filename || '文件名' }}.{{
              form.suffix || 'xls'
            }}
          </p>
        </ElFormItem>

        <ElFormItem label="文件格式">
          <ElSelect v-model="form.suffix" class="w-full">
            <ElOption
              v-for="s in suffixes"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem label="分割行数">
          <ElInputNumber v-model="form.rowNumber" :min="0" class="!w-full" />
        </ElFormItem>

        <ElFormItem label="已有输出文件">
          <ElSelect v-model="form.fileOutputMode" class="w-full">
            <ElOption
              v-for="m in existingTargetModes"
              :key="m.value"
              :label="m.label"
              :value="m.value"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem label="日期格式">
          <ElSelect
            v-model="form.dateFormat"
            :disabled="!form.useDateFormat"
            class="w-full"
            filterable
          >
            <ElOption v-for="f in dateFormats" :key="f" :label="f" :value="f" />
          </ElSelect>
        </ElFormItem>

        <div class="col-span-full flex flex-wrap gap-x-2">
          <ElCheckbox v-model="form.useDateFormat">指定日期格式</ElCheckbox>
          <ElCheckbox v-model="form.useStream">流式XLSX数据</ElCheckbox>
          <ElCheckbox v-model="form.useStepInfoSuffix"
            >文件名包含步骤号</ElCheckbox
          >
          <ElCheckbox v-model="form.useDateSuffix">文件名包含日期</ElCheckbox>
          <ElCheckbox v-model="form.useTimeSuffix">文件名包含时间</ElCheckbox>
          <ElCheckbox v-model="form.generateMode"
            >等待首行后再创建文件</ElCheckbox
          >
          <ElCheckbox v-model="form.nameInResult"
            >将文件名添加到结果</ElCheckbox
          >
        </div>
      </div>
    </ElTabPane>

    <!-- Sheet tab -->
    <ElTabPane label="工作表" name="sheet">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="工作表名称">
          <ElInput v-model="form.sheetName" placeholder="工作表名称" />
        </ElFormItem>

        <ElFormItem label="已有工作表">
          <ElSelect v-model="form.sheetOutputMode" class="w-full">
            <ElOption
              v-for="m in existingTargetModes"
              :key="m.value"
              :label="m.label"
              :value="m.value"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem label="">
          <ElCheckbox v-model="form.asActiveSheet">设为活动工作表</ElCheckbox>
        </ElFormItem>
      </div>
    </ElTabPane>

    <!-- Content tab -->
    <ElTabPane label="内容" name="content">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="起始单元格">
          <ElInput v-model="form.startPoint" placeholder="如 A1" />
        </ElFormItem>

        <ElFormItem label="写入已有行时">
          <ElSelect v-model="form.cellOutputMode" class="w-full">
            <ElOption
              v-for="m in rowWritingMethods"
              :key="m.value"
              :label="m.label"
              :value="m.value"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem label="跳过行数">
          <ElInputNumber v-model="form.deleteLines" :min="0" class="!w-full" />
        </ElFormItem>

        <ElFormItem label="起始前空行数">
          <ElInputNumber v-model="form.emptyLines" :min="0" class="!w-full" />
        </ElFormItem>

        <div class="col-span-full flex flex-wrap gap-x-2">
          <ElCheckbox v-model="form.useHeader">写入表头</ElCheckbox>
          <ElCheckbox v-model="form.useFooter">写入表尾</ElCheckbox>
          <ElCheckbox v-model="form.autoSize">自动调整列宽</ElCheckbox>
          <ElCheckbox v-model="form.recalculate">强制公式重新计算</ElCheckbox>
          <ElCheckbox v-model="form.keepStyle">保留已有样式</ElCheckbox>
          <ElCheckbox v-model="form.append">追加行</ElCheckbox>
          <ElCheckbox v-model="form.deleteHeader">移除表头</ElCheckbox>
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

        <ElTableColumn label="字段" min-width="120">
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
              placeholder="类型"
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

        <ElTableColumn label="格式" min-width="120">
          <template #default="{ row }">
            <ElSelect
              v-model="row.format"
              class="w-full"
              filterable
              placeholder="格式"
              size="small"
            >
              <ElOption
                v-for="f in fieldFormats"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </template>
        </ElTableColumn>

        <ElTableColumn label="样式" min-width="80">
          <template #default="{ row }">
            <ElInput v-model="row.style" placeholder="样式" size="small" />
          </template>
        </ElTableColumn>

        <ElTableColumn label="标题" min-width="80">
          <template #default="{ row }">
            <ElInput v-model="row.title" placeholder="标题" size="small" />
          </template>
        </ElTableColumn>

        <ElTableColumn label="表头样式" min-width="100">
          <template #default="{ row }">
            <ElInput
              v-model="row.headerStyle"
              placeholder="表头样式"
              size="small"
            />
          </template>
        </ElTableColumn>

        <ElTableColumn label="公式" min-width="80">
          <template #default="{ row }">
            <ElSelect
              v-model="row.formula"
              class="w-full"
              placeholder="公式"
              size="small"
            >
              <ElOption v-for="f in formulas" :key="f" :label="f" :value="f" />
            </ElSelect>
          </template>
        </ElTableColumn>

        <ElTableColumn label="链接" min-width="100">
          <template #default="{ row }">
            <ElInput v-model="row.link" placeholder="链接" size="small" />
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
</template>
