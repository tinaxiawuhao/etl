<script lang="ts" setup>
/**
 * ExcelInput — Excel 输入步骤
 *
 * 从 Vue 2 + Quasar 迁移至 Vue 3 + Composition API + TypeScript + Element Plus。
 * 功能：文件选择（下载目录）、Sheet 配置、字段映射（含格式/裁剪/重复等）。
 */

import type { ShellContext } from '../../types';

import { onMounted, ref, toRef } from 'vue';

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

import { requestClient } from '#/api/request';

import { useFormHydration, useKettleOptions } from '../../composables';

// ─── 类型 ─────────────────────────────────────────────────────────────────────

interface SheetInfoRow {
  sheetName: null | string;
  startColumn: null | number;
  startRow: null | number;
}

interface FieldRow {
  accuracy: number;
  category: string;
  currency: null | string;
  decimal: null | string;
  field: null | string;
  formatValue: null | string;
  groupBy: null | string;
  lengthValue: number;
  repeated: string;
  trimType: null | string;
}

interface DownloadDirOption {
  description: string;
  label: string;
  value: string;
}

interface Props {
  formData?: Record<string, any>;
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    spreadSheetType: 'JXL',
    downloadDir: '',
    filename: null as null | string,
    wildcard: null as null | string,
    limit: null as null | string,
    header: true,
    noEmpty: true,
    stopOnEmpty: true,
    runningInParallel: false,
    encoding: 'UTF-8',
    sheetInfos: [] as SheetInfoRow[],
    parameters: [] as FieldRow[],
    distribute: true,
  },
  toRef(props, 'formData'),
);

// ─── 选项常量 ─────────────────────────────────────────────────────────────────

const { options: spreadSheetTypeOptions } = useKettleOptions(
  'excel-input.spreadsheet-types',
);
const { values: categories } = useKettleOptions('value-meta.types');
const { values: formats } = useKettleOptions('conversion.formats');
const { options: trimTypeOptions } = useKettleOptions('value-meta.trim-types');

const repeatedOptions = [
  { label: '是', value: 'true' },
  { label: '否', value: 'false' },
];

const encodingOptions = [
  'Big5',
  'Big5-HKSCS',
  'CESU-8',
  'EUC-JP',
  'EUC-KR',
  'GB18030',
  'GB2312',
  'GBK',
  'IBM-Thai',
  'IBM00858',
  'IBM01140',
  'IBM01141',
  'IBM01142',
  'IBM01143',
  'IBM01144',
  'IBM01145',
  'IBM01146',
  'IBM01147',
  'IBM01148',
  'IBM01149',
  'IBM037',
  'IBM1026',
  'IBM1047',
  'IBM273',
  'IBM277',
  'IBM278',
  'IBM280',
  'IBM284',
  'IBM285',
  'IBM290',
  'IBM297',
  'IBM420',
  'IBM424',
  'IBM437',
  'IBM500',
  'IBM775',
  'IBM850',
  'IBM852',
  'IBM855',
  'IBM857',
  'IBM860',
  'IBM861',
  'IBM862',
  'IBM863',
  'IBM864',
  'IBM865',
  'IBM866',
  'IBM868',
  'IBM869',
  'IBM870',
  'IBM871',
  'IBM918',
  'ISO-2022-CN',
  'ISO-2022-JP',
  'ISO-2022-JP-2',
  'ISO-2022-KR',
  'ISO-8859-1',
  'ISO-8859-13',
  'ISO-8859-15',
  'ISO-8859-2',
  'ISO-8859-3',
  'ISO-8859-4',
  'ISO-8859-5',
  'ISO-8859-6',
  'ISO-8859-7',
  'ISO-8859-8',
  'ISO-8859-9',
  'JIS_X0201',
  'JIS_X0212-1990',
  'KOI8-R',
  'KOI8-U',
  'Shift_JIS',
  'TIS-620',
  'US-ASCII',
  'UTF-16',
  'UTF-16BE',
  'UTF-16LE',
  'UTF-32',
  'UTF-32BE',
  'UTF-32LE',
  'UTF-8',
  'windows-1250',
  'windows-1251',
  'windows-1252',
  'windows-1253',
  'windows-1254',
  'windows-1255',
  'windows-1256',
  'windows-1257',
  'windows-1258',
  'windows-31j',
  'x-Big5-HKSCS-2001',
  'x-Big5-Solaris',
  'x-COMPOUND_TEXT',
  'x-euc-jp-linux',
  'x-EUC-TW',
  'x-eucJP-Open',
  'x-IBM1006',
  'x-IBM1025',
  'x-IBM1046',
  'x-IBM1097',
  'x-IBM1098',
  'x-IBM1112',
  'x-IBM1122',
  'x-IBM1123',
  'x-IBM1124',
  'x-IBM1166',
  'x-IBM1364',
  'x-IBM1381',
  'x-IBM1383',
  'x-IBM300',
  'x-IBM33722',
  'x-IBM737',
  'x-IBM833',
  'x-IBM834',
  'x-IBM856',
  'x-IBM874',
  'x-IBM875',
  'x-IBM921',
  'x-IBM922',
  'x-IBM930',
  'x-IBM933',
  'x-IBM935',
  'x-IBM937',
  'x-IBM939',
  'x-IBM942',
  'x-IBM942C',
  'x-IBM943',
  'x-IBM943C',
  'x-IBM948',
  'x-IBM949',
  'x-IBM949C',
  'x-IBM950',
  'x-IBM964',
  'x-IBM970',
  'x-ISCII91',
  'x-ISO-2022-CN-CNS',
  'x-ISO-2022-CN-GB',
  'x-iso-8859-11',
  'x-JIS0208',
  'x-JISAutoDetect',
  'x-Johab',
  'x-MacArabic',
  'x-MacCentralEurope',
  'x-MacCroatian',
  'x-MacCyrillic',
  'x-MacDingbat',
  'x-MacGreek',
  'x-MacHebrew',
  'x-MacIceland',
  'x-MacRoman',
  'x-MacRomania',
  'x-MacSymbol',
  'x-MacThai',
  'x-MacTurkish',
  'x-MacUkraine',
  'x-MS932_0213',
  'x-MS950-HKSCS',
  'x-MS950-HKSCS-XP',
  'x-mswin-936',
  'x-PCK',
  'x-SJIS_0213',
  'x-UTF-16LE-BOM',
  'X-UTF-32BE-BOM',
  'X-UTF-32LE-BOM',
  'x-windows-50220',
  'x-windows-50221',
  'x-windows-874',
  'x-windows-949',
  'x-windows-950',
  'x-windows-iso2022jp',
];

// ─── 下载目录 ─────────────────────────────────────────────────────────────────

const downloadDirOptions = ref<DownloadDirOption[]>([]);

onMounted(async () => {
  const ctx = props.shellContext;
  if (!ctx?.projectId) return;
  try {
    const result = await requestClient.post<any[]>('/attachmentStorageList', {
      projectId: ctx.projectId,
      shellParentId: ctx.parentId,
    });
    downloadDirOptions.value = result.map((ele) => ({
      description: ele.storageDirRelative,
      label: ele.shellName,
      value: ele.storageDir,
    }));
  } catch {
    // 加载失败时保持空列表
  }
});

// ─── Sheet 表操作 ─────────────────────────────────────────────────────────────

function addSheetInfo() {
  form.sheetInfos.push({
    sheetName: null,
    startRow: null,
    startColumn: null,
  });
}

function deleteSheet(index: number) {
  form.sheetInfos.splice(index, 1);
}

// ─── 字段表操作 ───────────────────────────────────────────────────────────────

function addParameter() {
  form.parameters.push({
    field: null,
    category: 'String',
    formatValue: null,
    lengthValue: -1,
    accuracy: -1,
    currency: null,
    decimal: null,
    groupBy: null,
    trimType: null,
    repeated: 'false',
  });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

// ─── 表单提交 ────────────────────────────────────────────────────────────────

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
    <!-- 基础信息 -->
    <ElTabPane label="基础配置" name="basic">
      <div class="grid grid-cols-2 gap-x-4">
        <ElFormItem label="步骤名称" required>
          <ElInput v-model="form.name" placeholder="请输入步骤名称" />
        </ElFormItem>
        <ElFormItem label="电子表格类型">
          <ElSelect v-model="form.spreadSheetType" class="w-full">
            <ElOption
              v-for="opt in spreadSheetTypeOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="下载目录">
          <ElSelect
            v-model="form.downloadDir"
            class="w-full"
            clearable
            placeholder="选择下载目录"
          >
            <ElOption
              v-for="opt in downloadDirOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            >
              <span>{{ opt.label }}</span>
              <span class="text-muted-foreground ml-2 text-xs">
                相对路径: $&#123;download.dir&#125;{{ opt.description }}
              </span>
            </ElOption>
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="文件名">
          <ElInput v-model="form.filename" placeholder="请输入文件名" />
        </ElFormItem>
        <ElFormItem label="通配符">
          <ElInput v-model="form.wildcard" placeholder="请输入通配符" />
        </ElFormItem>
        <ElFormItem label="行限制">
          <ElInput v-model="form.limit" placeholder="请输入行限制" />
        </ElFormItem>
        <ElFormItem label="编码">
          <ElSelect
            v-model="form.encoding"
            class="w-full"
            filterable
            placeholder="选择编码"
          >
            <ElOption
              v-for="enc in encodingOptions"
              :key="enc"
              :label="enc"
              :value="enc"
            />
          </ElSelect>
        </ElFormItem>
        <div class="col-span-2 flex flex-wrap">
          <ElCheckbox v-model="form.header">包含表头</ElCheckbox>
          <ElCheckbox v-model="form.noEmpty">忽略空行</ElCheckbox>
          <ElCheckbox v-model="form.stopOnEmpty">空文件时停止</ElCheckbox>
        </div>
      </div>
    </ElTabPane>

    <!-- Sheet 配置 -->
    <ElTabPane label="Sheet 配置" name="sheet">
      <div class="mb-2 flex justify-end">
        <ElButton size="small" type="primary" @click="addSheetInfo">
          添加
        </ElButton>
      </div>
      <ElTable :data="form.sheetInfos" border max-height="400" stripe>
        <ElTableColumn label="操作" width="70">
          <template #default="{ $index }">
            <ElButton
              link
              size="small"
              type="danger"
              @click="deleteSheet($index)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn label="Sheet 名称" min-width="150">
          <template #default="{ row }">
            <ElInput
              v-model="row.sheetName"
              placeholder="Sheet 名称"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="起始行" width="120">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.startRow"
              controls-position="right"
              placeholder="起始行"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="起始列" width="120">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.startColumn"
              controls-position="right"
              placeholder="起始列"
              size="small"
            />
          </template>
        </ElTableColumn>
      </ElTable>
    </ElTabPane>

    <!-- 字段映射 -->
    <ElTabPane label="字段" name="field">
      <div class="mb-2 flex justify-end">
        <ElButton size="small" type="primary" @click="addParameter">
          添加
        </ElButton>
      </div>
      <ElTable :data="form.parameters" border max-height="500" stripe>
        <ElTableColumn fixed label="操作" width="70">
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
        <ElTableColumn fixed label="字段名" min-width="120">
          <template #default="{ row }">
            <ElInput v-model="row.field" placeholder="字段名" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="类型" min-width="130">
          <template #default="{ row }">
            <ElSelect
              v-model="row.category"
              class="w-full"
              placeholder="类型"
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
        <ElTableColumn label="格式" min-width="160">
          <template #default="{ row }">
            <ElSelect
              v-model="row.formatValue"
              class="w-full"
              clearable
              filterable
              placeholder="格式"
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
        <ElTableColumn label="长度" width="100">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.lengthValue"
              class="!w-full"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="精度" width="100">
          <template #default="{ row }">
            <ElInputNumber
              v-model="row.accuracy"
              class="!w-full"
              controls-position="right"
              size="small"
            />
          </template>
        </ElTableColumn>
        <ElTableColumn label="货币格式" min-width="110">
          <template #default="{ row }">
            <ElInput v-model="row.currency" placeholder="货币" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="小数符号" min-width="110">
          <template #default="{ row }">
            <ElInput v-model="row.decimal" placeholder="小数" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="分组符号" min-width="110">
          <template #default="{ row }">
            <ElInput v-model="row.groupBy" placeholder="分组" size="small" />
          </template>
        </ElTableColumn>
        <ElTableColumn label="裁剪方式" min-width="120">
          <template #default="{ row }">
            <ElSelect
              v-model="row.trimType"
              class="w-full"
              clearable
              placeholder="裁剪"
              size="small"
            >
              <ElOption
                v-for="opt in trimTypeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
        <ElTableColumn label="重复" width="90">
          <template #default="{ row }">
            <ElSelect
              v-model="row.repeated"
              class="w-full"
              placeholder="选择"
              size="small"
            >
              <ElOption
                v-for="opt in repeatedOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElTabPane>
  </ElTabs>
</template>
