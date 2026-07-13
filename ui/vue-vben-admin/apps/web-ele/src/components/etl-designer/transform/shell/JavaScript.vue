<script lang="ts" setup>
/**
 * JavaScript — JavaScript 脚本步骤
 *
 * 从 Vue 2 + Quasar 迁移至 Vue 3 + Composition API + TypeScript + Element Plus。
 * 功能：JavaScript 脚本编辑、输出字段映射、帮助文档浏览器（常量/函数/输入参数）。
 */

import type { StepNode } from '../../types';

import { ref, toRef, watch } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDialog,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
  ElTree,
} from 'element-plus';

import CodeEditor from '../../base/CodeEditor.vue';
import {
  useFormHydration,
  useKettleOptions,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface OutputFieldRow {
  accuracy: number;
  category: string;
  field: null | string;
  lengthValue: number;
  name: null | string;
  rename: null | string;
}

interface TreeNode {
  children?: TreeNode[];
  label: string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    script: null as null | string,
    compatible: false,
    level: 9,
    distribute: true,
    parameters: [] as OutputFieldRow[],
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

// ─── 常量 ─────────────────────────────────────────────────────────────────────

const { values: categories } = useKettleOptions('value-meta.types');
const renames = ['Y', 'N'];

watch(
  () => form.parameters.map((row) => row.name),
  (names) => {
    names.forEach((name, index) => {
      if (name && name.trim()) {
        form.parameters[index].rename = 'Y';
      }
    });
  },
  { deep: true },
);

const constants: TreeNode[] = [
  { label: 'SKIP_TRANSFORMATION' },
  { label: 'ERROR_TRANSFORMATION' },
  { label: 'CONTINUE_TRANSFORMATION' },
];

const functions: TreeNode[] = [
  {
    label: 'String Functions',
    children: [
      { label: 'date2str(var)' },
      { label: 'date2str(var, var)' },
      { label: 'date2str(var, var, var)' },
      { label: 'date2str(var, var, var, var)' },
      { label: 'escapeHtml(var)' },
      { label: 'escapeSQL(var)' },
      { label: 'escapeXml(var)' },
      { label: 'fillString(var)' },
      { label: 'getOcuranceString' },
      { label: 'indexOf(var, var)' },
      { label: 'indexOf(var, var, var)' },
      { label: 'initCap(var)' },
      { label: 'lower(var)' },
      { label: 'lpad(var, var, var)' },
      { label: 'ltrim(var)' },
      { label: 'num2str(var)' },
      { label: 'num2str(var, var)' },
      { label: 'num2str(var, var, var)' },
      { label: 'protectXMLCDATA(var)' },
      { label: 'removeCRLF(var)' },
      { label: 'replace(var, var, var)' },
      { label: 'rpad(var, var, var)' },
      { label: 'rtrim(var)' },
      { label: 'str2RegExp(var, var)' },
      { label: 'substr(var, var)' },
      { label: 'substr(var, var, var)' },
      { label: 'trim(var)' },
      { label: 'unEscapeHtml(var)' },
      { label: 'unEscapeXml(var)' },
      { label: 'upper(var)' },
    ],
  },
  {
    label: 'Numeric Functions',
    children: [
      { label: 'abs(var)' },
      { label: 'ceil(var)' },
      { label: 'floor(var)' },
      { label: 'str2num(var)' },
      { label: 'str2num(var, var)' },
      { label: 'trunc(var)' },
    ],
  },
  {
    label: 'Date Functions',
    children: [
      { label: 'dateAdd(var, var, var)' },
      { label: 'dateDiff(var, var, var)' },
      { label: 'getDayNumber(var, var)' },
      { label: 'getFiscalDate(var, var)' },
      { label: 'getNextWorkingDay(var)' },
      { label: 'month(var)' },
      { label: 'quarter(var)' },
      { label: 'str2date(var)' },
      { label: 'str2date(var, var)' },
      { label: 'str2date(var, var, var)' },
      { label: 'str2date(var, var, var, var)' },
      { label: 'truncDate(var, var)' },
      { label: 'week(var)' },
      { label: 'year(var)' },
    ],
  },
  {
    label: 'Logic Functions',
    children: [
      { label: 'isCodepage(var, var)' },
      { label: 'isDate(var)' },
      { label: 'isEmpty(var)' },
      { label: 'isMailValid(var)' },
      { label: 'isNum(var)' },
      { label: 'isRegExp(var, var)' },
      { label: 'isWorkingDay(var)' },
    ],
  },
  {
    label: 'Special Functions',
    children: [
      { label: 'Alert(var)' },
      { label: 'LoadScriptFile(var)' },
      { label: 'LoadScriptFromTab(var)' },
      { label: 'LuhnCheck(var)' },
      { label: 'appendToFile(var, var)' },
      { label: 'decode(var, var, var)' },
      { label: 'execProcess(var)' },
      { label: 'fireToDB(var, var)' },
      { label: 'getDigitsOnly(var)' },
      { label: 'getEnvironmentVar(var)' },
      { label: 'getProcessCount(var)' },
      { label: 'getTransformationName()' },
      { label: 'getVariable(var, var)' },
      { label: 'print(var)' },
      { label: 'println(var)' },
      { label: 'removeDigits(var)' },
      { label: 'resolveIP(var)' },
      { label: 'sendMail(var, var, var, var)' },
      { label: 'setEnvironmentVar(var, var)' },
      { label: 'setVariable(var)' },
      { label: 'writeToLog(var)' },
      { label: 'writeToLog(var, var)' },
    ],
  },
  {
    label: 'File Functions',
    children: [
      { label: 'copyFile(var, var, var)' },
      { label: 'createFolder(var)' },
      { label: 'deleteFile(var)' },
      { label: 'fileExists(var)' },
      { label: 'getFileExtension(var)' },
      { label: 'getFileSize(var)' },
      { label: 'getLastModifiedTime(var)' },
      { label: 'getParentFoldername(var)' },
      { label: 'getShortFilename(var)' },
      { label: 'isFIle(var)' },
      { label: 'isFolder(var)' },
      { label: 'loadFileContent(var)' },
      { label: 'loadFileContent(var, var)' },
      { label: 'moveFile(var, var, var)' },
      { label: 'touch(var)' },
    ],
  },
];

// ─── 帮助对话框 ───────────────────────────────────────────────────────────────

const helpDialogVisible = ref(false);
const helpDialogTab = ref('input');

/** 将上游字段列表转换为树节点 */
function buildSourceFieldTree(): TreeNode[] {
  return sourceFields.value.map((f) => ({ label: f }));
}

function openHelpDialog() {
  helpDialogVisible.value = true;
}

// ─── 输出字段表操作 ───────────────────────────────────────────────────────────

function addParameter() {
  form.parameters.push({
    field: null,
    name: null,
    category: 'String',
    lengthValue: -1,
    accuracy: -1,
    rename: null,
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
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- 基础信息 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <div class="grid grid-cols-2 gap-x-4">
            <ElFormItem label="优化级别">
              <ElInputNumber
                v-model="form.level"
                :min="0"
                controls-position="right"
              />
            </ElFormItem>
            <ElFormItem label="兼容模式">
              <ElCheckbox v-model="form.compatible">启用</ElCheckbox>
            </ElFormItem>
          </div>
        </div>

        <ElFormItem label="JavaScript 脚本">
          <CodeEditor
            v-model="form.script"
            class="w-full"
            language="javascript"
          />
        </ElFormItem>

        <div class="mb-2 flex items-center justify-between">
          <ElButton size="small" @click="openHelpDialog"> 查看帮助 </ElButton>
          <ElButton size="small" type="primary" @click="addParameter">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.parameters" border height="180" stripe>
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
              <ElInput v-model="row.field" placeholder="字段" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="名称" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.name" placeholder="名称" size="small" />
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
          <ElTableColumn label="长度" width="100">
            <template #default="{ row }">
              <ElInputNumber
                v-model="row.lengthValue"
                controls-position="right"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="精度" width="100">
            <template #default="{ row }">
              <ElInputNumber
                v-model="row.accuracy"
                controls-position="right"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="重命名" width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.rename"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption v-for="r in renames" :key="r" :label="r" :value="r" />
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

    <!-- 帮助对话框 -->
    <ElDialog
      v-model="helpDialogVisible"
      title="JavaScript 参考文档"
      top="5vh"
      width="90%"
    >
      <ElTabs v-model="helpDialogTab">
        <ElTabPane label="常量" name="constant">
          <ElTree
            :data="constants"
            :props="{ label: 'label', children: 'children' }"
            node-key="label"
          />
        </ElTabPane>
        <ElTabPane label="函数" name="function">
          <ElTree
            :data="functions"
            :props="{ label: 'label', children: 'children' }"
            node-key="label"
          />
        </ElTabPane>
        <ElTabPane label="输入参数" name="input">
          <ElTree
            :data="buildSourceFieldTree()"
            :props="{ label: 'label', children: 'children' }"
            node-key="label"
          />
        </ElTabPane>
      </ElTabs>
    </ElDialog>
  </div>
</template>
