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
  accuracy: string | null;
  category: string | null;
  currency: string | null;
  decimal: string | null;
  emptyValue: string | null;
  field: string | null;
  format: string | null;
  groupBy: string | null;
  lengthValue: string | null;
  trimType: string | null;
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
    filename: '',
    suffix: 'txt',
    separator: ';',
    enclosure: '"',
    endedLine: '',
    compression: 'None',
    encoding: 'UTF-8',
    addStepNr: false,
    addPartNr: false,
    addDate: false,
    addTime: false,
    addFileToResult: false,
    append: false,
    enclForced: false,
    disableEnclosureFix: false,
    header: false,
    footer: false,
    pad: false,
    fastDump: false,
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
const { values: fieldFormats } = useKettleOptions('conversion.formats');
const { options: trimTypeOptions } = useKettleOptions('value-meta.trim-types');

const compressionOptions = ['None', 'GZip', 'Hadoop-snappy', 'Snappy', 'Zip'];

const encodingOptions = [
  'UTF-8',
  'UTF-16',
  'UTF-16BE',
  'UTF-16LE',
  'UTF-32',
  'UTF-32BE',
  'UTF-32LE',
  'US-ASCII',
  'ISO-8859-1',
  'ISO-8859-2',
  'ISO-8859-15',
  'GB2312',
  'GBK',
  'GB18030',
  'Big5',
  'EUC-JP',
  'EUC-KR',
  'Shift_JIS',
  'windows-1250',
  'windows-1251',
  'windows-1252',
  'windows-1253',
  'windows-1254',
  'windows-1255',
  'windows-1256',
  'windows-1257',
  'windows-1258',
];

function insertTab() {
  form.separator += '\t';
}

// --- Parameter CRUD ---
function addParameter() {
  form.parameters.push({
    field: null,
    category: null,
    format: null,
    lengthValue: null,
    accuracy: null,
    currency: null,
    decimal: null,
    groupBy: null,
    trimType: null,
    emptyValue: null,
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
        lengthValue: null,
        accuracy: null,
        currency: null,
        decimal: null,
        groupBy: null,
        trimType: null,
        emptyValue: null,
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
      lengthValue: null,
      accuracy: null,
      currency: null,
      decimal: null,
      groupBy: null,
      trimType: null,
      emptyValue: null,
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
  <div>
    <ElTabs model-value="basic">
      <!-- Basic tab -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>

          <ElFormItem label="行结束符">
            <ElInput v-model="form.endedLine" placeholder="行结束符" />
          </ElFormItem>

          <ElFormItem label="文件名">
            <ElInput v-model="form.filename" placeholder="文件名" />
            <p v-if="storageHint" class="mt-1 text-xs text-gray-400">
              存储路径：{{ storageHint }}{{ form.filename || '文件名' }}.{{ form.suffix || 'txt' }}
            </p>
          </ElFormItem>

          <ElFormItem label="后缀">
            <ElInput v-model="form.suffix" placeholder="文件后缀" />
          </ElFormItem>

          <div class="col-span-full flex flex-wrap gap-x-1">
            <ElCheckbox v-model="form.addStepNr">添加步骤编号</ElCheckbox>
            <ElCheckbox v-model="form.addPartNr">添加分区编号</ElCheckbox>
            <ElCheckbox v-model="form.addDate">添加日期</ElCheckbox>
            <ElCheckbox v-model="form.addTime">添加时间</ElCheckbox>
            <ElCheckbox v-model="form.addFileToResult">添加文件名到结果</ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- Content tab -->
      <ElTabPane label="内容" name="content">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="编码">
            <ElSelect v-model="form.encoding" class="w-full" filterable>
              <ElOption
                v-for="enc in encodingOptions"
                :key="enc"
                :label="enc"
                :value="enc"
              />
            </ElSelect>
          </ElFormItem>

          <ElFormItem label="压缩">
            <ElSelect v-model="form.compression" class="w-full">
              <ElOption
                v-for="c in compressionOptions"
                :key="c"
                :label="c"
                :value="c"
              />
            </ElSelect>
          </ElFormItem>

          <ElFormItem label="分隔符">
            <div class="flex w-full items-center gap-2">
              <ElInput v-model="form.separator" class="flex-1" />
              <ElButton @click="insertTab">插入TAB</ElButton>
            </div>
          </ElFormItem>

          <ElFormItem label="封闭符">
            <ElInput v-model="form.enclosure" placeholder="封闭符" />
          </ElFormItem>

          <div class="col-span-full flex flex-wrap">
            <ElCheckbox v-model="form.enclForced">强制封闭</ElCheckbox>
            <ElCheckbox v-model="form.disableEnclosureFix">禁用封闭修复</ElCheckbox>
            <ElCheckbox v-model="form.append">追加</ElCheckbox>
            <ElCheckbox v-model="form.pad">填充字段</ElCheckbox>
            <ElCheckbox v-model="form.header">包含表头</ElCheckbox>
            <ElCheckbox v-model="form.footer">包含表尾</ElCheckbox>
            <ElCheckbox v-model="form.fastDump">快速导出</ElCheckbox>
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

          <ElTableColumn label="长度" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.lengthValue" placeholder="长度" size="small" />
            </template>
          </ElTableColumn>

          <ElTableColumn label="精度" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.accuracy" placeholder="精度" size="small" />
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

          <ElTableColumn label="裁剪" min-width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.trimType"
                class="w-full"
                placeholder="裁剪"
                size="small"
              >
                <ElOption
                  v-for="t in trimTypeOptions"
                  :key="t.value"
                  :label="t.label"
                  :value="t.value"
                />
              </ElSelect>
            </template>
          </ElTableColumn>

          <ElTableColumn label="空值" min-width="80">
            <template #default="{ row }">
              <ElInput v-model="row.emptyValue" placeholder="空值" size="small" />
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
