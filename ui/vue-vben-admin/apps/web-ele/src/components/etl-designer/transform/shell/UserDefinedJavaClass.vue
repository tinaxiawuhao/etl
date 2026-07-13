<script lang="ts" setup>
/**
 * UserDefinedJavaClass — 自定义 Java 类步骤
 *
 * 从 Vue 2 + Quasar 迁移至 Vue 3 + Composition API + TypeScript + Element Plus。
 * 功能：Java 代码编辑、输出字段映射、Java 参数、信息步骤、目标步骤、帮助文档浏览器。
 */

import type { StepNode } from '../../types';

import { computed, ref, toRef } from 'vue';

import {
  ElButton,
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

// ─── 类型 ─────────────────────────────────────────────────────────────────────

interface OutputFieldRow {
  accuracy: number;
  category: string;
  field: null | string;
  lengthValue: number;
}

interface JavaParamRow {
  description: null | string;
  tag: null | string;
  value: null | string;
}

interface InfoStepRow {
  description: null | string;
  step: null | string;
  tag: null | string;
}

interface TargetStepRow {
  description: null | string;
  step: null | string;
  tag: null | string;
}

interface TreeNode {
  children?: TreeNode[];
  label: string;
}

interface CodeMapping {
  code: string;
  label: string;
}

interface Props {
  formData?: Record<string, any>;
  nextSteps?: StepNode[];
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    script: null as null | string,
    outputFields: [] as OutputFieldRow[],
    javaParams: [] as JavaParamRow[],
    infoSteps: [] as InfoStepRow[],
    targetSteps: [] as TargetStepRow[],
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { previousStepOptions, sourceFields } = useSourceFields(
  toRef(props, 'previousSteps'),
);

const { values: categories } = useKettleOptions('value-meta.types');

// ─── 下游步骤选项 ─────────────────────────────────────────────────────────────

const nextStepOptions = computed(() => {
  const steps = props.nextSteps;
  if (!steps) return [];
  return steps.map((s) => ({ label: s.title, value: s.value ?? s.title }));
});

// ─── 帮助对话框 ───────────────────────────────────────────────────────────────

const helpDialogVisible = ref(false);
const helpDialogTab = ref('function');
const selectedFunction = ref<null | string>(null);

const functions: TreeNode[] = [
  {
    label: 'Common use',
    children: [
      { label: 'Main' },
      { label: 'Implement init' },
      { label: 'Implement dispose' },
      { label: 'getRow' },
      { label: 'getRowFrom' },
      { label: 'putRow' },
      { label: 'putRowTo' },
      { label: 'putError' },
      { label: 'setErrors' },
      { label: 'stopAll' },
      { label: 'setOutputDone' },
      { label: 'getVariable' },
      { label: 'checkFeedback' },
      { label: 'addResultFile' },
      { label: 'getResultFiles' },
    ],
  },
  {
    label: 'Step status',
    children: [
      { label: 'incrementLinesInput' },
      { label: 'incrementLinesOutput' },
      { label: 'incrementLinesRead' },
      { label: 'incrementLinesRejected' },
      { label: 'incrementLinesSkipped' },
      { label: 'incrementLinesWritten' },
      { label: 'getLinesInput' },
      { label: 'getLinesOutput' },
      { label: 'getLinesRead' },
      { label: 'getLinesRejected' },
      { label: 'getLinesSkipped' },
      { label: 'getLinesUpdated' },
      { label: 'getLinesWritten' },
      { label: 'getProcessed' },
      { label: 'getStatus' },
      { label: 'getStatusDescription' },
      { label: 'decrementLinesRead' },
      { label: 'decrementLinesWritten' },
      { label: 'setLinesInput' },
      { label: 'setLinesOutput' },
      { label: 'setLinesRead' },
      { label: 'setLinesRejected' },
      { label: 'setLinesSkipped' },
      { label: 'setLinesUpdated' },
      { label: 'setLinesWritten' },
    ],
  },
  {
    label: 'Step logging',
    children: [
      { label: 'logBasic' },
      { label: 'logDebug' },
      { label: 'logDetailed' },
      { label: 'logError(msg)' },
      { label: 'logError(msg,e)' },
      { label: 'logMinimal' },
      { label: 'logRowlevel' },
      { label: 'logSummary' },
    ],
  },
  {
    label: 'Step/Row listeners',
    children: [
      { label: 'addRowListener' },
      { label: 'addStepListener' },
      { label: 'getRowListeners' },
      { label: 'getStepListeners' },
      { label: 'removeRowListener' },
    ],
  },
  {
    label: 'Row manipulation',
    children: [
      { label: 'getInputRowMeta' },
      { label: 'getErrorRowMeta' },
      { label: 'getInputRowSets' },
      { label: 'getOutputRowSets' },
      { label: 'findInputRowSet(sourceStep)' },
      { label: 'findInputRowSet(from, fromcopy, to tocopy)' },
      { label: 'findOutputRowSet(targetStep)' },
      { label: 'findOutputRowSet(from, fromcopy, to tocopy)' },
    ],
  },
  {
    label: 'Uncommon use',
    children: [
      { label: 'getStepMeta' },
      { label: 'getTrans' },
      { label: 'getTransMeta' },
      { label: 'getStepDataInterface' },
      { label: 'getPartitionID' },
      { label: 'getPartitionTargets' },
      { label: 'getRepartitioning' },
      { label: 'isPartitioned' },
      { label: 'getClusterSize' },
      { label: 'getCopy' },
      { label: 'getErrors' },
      { label: 'getRuntime' },
      { label: 'getSlaveNr' },
      { label: 'getSocketRepository' },
      { label: 'getStepname' },
      { label: 'getTypeId' },
      { label: 'getUniqueStepCountAcrossSlaves' },
      { label: 'getUniqueStepNrAcrossSlaves' },
      { label: 'isDistributed' },
      { label: 'setVariable' },
    ],
  },
];

const mappings: CodeMapping[] = [
  {
    label: 'Main',
    code: `public boolean processRow(StepMetaInterface smi, StepDataInterface sdi) throws KettleException {
  if (first) {
    first = false;

    /* TODO: Your code here. (Using info fields)

    FieldHelper infoField = get(Fields.Info, "info_field_name");

    RowSet infoStream = findInfoRowSet("info_stream_tag");

    Object[] infoRow = null;

    int infoRowCount = 0;

    // Read all rows from info step before calling getRow() method, which returns first row from any
    // input rowset. As rowMeta for info and input steps varies getRow() can lead to errors.
    while((infoRow = getRowFrom(infoStream)) != null){

      // do something with info data
      infoRowCount++;
    }
    */
  }

  Object[] r = getRow();

  if (r == null) {
    setOutputDone();
    return false;
  }

  // It is always safest to call createOutputRow() to ensure that your output row's Object[] is large
  // enough to handle any new fields you are creating in this step.
  r = createOutputRow(r, data.outputRowMeta.size());

  /* TODO: Your code here. (See Sample)

  // Get the value from an input field
  String foobar = get(Fields.In, "a_fieldname").getString(r);

  foobar += "bar";

  // Set a value in a new output field
  get(Fields.Out, "output_fieldname").setValue(r, foobar);

  */
  // Send the row on to the next step.
  putRow(data.outputRowMeta, r);

  return true;
}`,
  },
  {
    label: 'Implement init',
    code: `public boolean init(StepMetaInterface smi, StepDataInterface sdi) {
  parent.initImpl(smi, sdi);
}`,
  },
  {
    label: 'Implement dispose',
    code: `public void dispose(StepMetaInterface smi, StepDataInterface sdi) {
  parent.disposeImpl(smi, sdi);
}`,
  },
  { label: 'getRow', code: 'Object[] r = getRow();' },
  { label: 'getRowFrom', code: 'Object[] row = getRowFrom(rowSet);' },
  { label: 'putRow', code: 'putRow(row, data);' },
  { label: 'putRowTo', code: 'putRowTo(rowMeta, row, rowSet);' },
  {
    label: 'putError',
    code: 'putError(rowMeta, row, nrErrors, errorDescriptions, fieldNames, errorCodes);',
  },
  { label: 'setErrors', code: 'setErrors(1);' },
  { label: 'stopAll', code: 'stopAll();' },
  { label: 'setOutputDone', code: 'setOutputDone();' },
  {
    label: 'getVariable',
    code: 'String getVariable = getVariable(variableName, defaultValue);',
  },
  {
    label: 'checkFeedback',
    code: 'boolean checkFeedback = checkFeedback(lines);',
  },
  { label: 'addResultFile', code: 'addResultFile(resultFile);' },
  { label: 'getResultFiles', code: 'Map getResultFiles = getResultFiles();' },
  { label: 'getStepMeta', code: 'StepMeta getStepMeta = getStepMeta();' },
  { label: 'getTrans', code: 'Trans getTrans = getTrans();' },
  { label: 'getTransMeta', code: 'TransMeta getTransMeta = getTransMeta();' },
  {
    label: 'getStepDataInterface',
    code: 'StepDataInterface getStepDataInterface = getStepDataInterface();',
  },
  {
    label: 'getPartitionID',
    code: 'String getPartitionID = getPartitionID();',
  },
  {
    label: 'getPartitionTargets',
    code: 'Map getPartitionTargets = getPartitionTargets();',
  },
  {
    label: 'getRepartitioning',
    code: 'int getRepartitioning = getRepartitioning();',
  },
  { label: 'isPartitioned', code: 'boolean isPartitioned = isPartitioned();' },
  { label: 'getClusterSize', code: 'int getClusterSize = getClusterSize();' },
  { label: 'getCopy', code: 'int getCopy = getCopy();' },
  { label: 'getErrors', code: 'long getErrors = getErrors();' },
  { label: 'getRuntime', code: 'long getRuntime = getRuntime();' },
  { label: 'getSlaveNr', code: 'int getSlaveNr = getSlaveNr();' },
  {
    label: 'getSocketRepository',
    code: 'SocketRepository getSocketRepository = getSocketRepository();',
  },
  { label: 'getStepname', code: 'String getStepname = getStepname();' },
  { label: 'getTypeId', code: 'String getTypeId = getTypeId();' },
  {
    label: 'getUniqueStepCountAcrossSlaves',
    code: 'int getUniqueStepCountAcrossSlaves = getUniqueStepCountAcrossSlaves();',
  },
  {
    label: 'getUniqueStepNrAcrossSlaves',
    code: 'int getUniqueStepNrAcrossSlaves = getUniqueStepNrAcrossSlaves();',
  },
  { label: 'isDistributed', code: 'boolean isDistributed = isDistributed();' },
  { label: 'setVariable', code: 'setVariable(variableName, variableValue);' },
  {
    label: 'getInputRowMeta',
    code: 'RowMetaInterface getInputRowMeta = getInputRowMeta();',
  },
  {
    label: 'getErrorRowMeta',
    code: 'RowMetaInterface getErrorRowMeta = getErrorRowMeta();',
  },
  {
    label: 'getInputRowSets',
    code: 'List getInputRowSets = getInputRowSets();',
  },
  {
    label: 'getOutputRowSets',
    code: 'List getOutputRowSets = getOutputRowSets();',
  },
  {
    label: 'findInputRowSet(sourceStep)',
    code: 'RowSet findInputRowSet = findInputRowSet(sourceStep);',
  },
  {
    label: 'findInputRowSet(from, fromcopy, to tocopy)',
    code: 'RowSet findInputRowSet = findInputRowSet(from, fromcopy, to, tocopy);',
  },
  {
    label: 'findOutputRowSet(targetStep)',
    code: 'RowSet findOutputRowSet = findOutputRowSet(targetStep);',
  },
  {
    label: 'findOutputRowSet(from, fromcopy, to tocopy)',
    code: 'RowSet findOutputRowSet = findOutputRowSet(from, fromcopy, to, tocopy);',
  },
  { label: 'addRowListener', code: 'addRowListener(rowListener);' },
  { label: 'addStepListener', code: 'addStepListener(stepListener);' },
  {
    label: 'getRowListeners',
    code: 'List getRowListeners = getRowListeners();',
  },
  {
    label: 'getStepListeners',
    code: 'List getStepListeners = getStepListeners();',
  },
  { label: 'removeRowListener', code: 'removeRowListener(rowListener);' },
  { label: 'logBasic', code: 'logBasic(msg);' },
  { label: 'logDebug', code: 'logDebug(msg);' },
  { label: 'logDetailed', code: 'logDetailed(msg);' },
  { label: 'logError(msg)', code: 'logError(msg);' },
  { label: 'logError(msg,e)', code: 'logError(msg, e);' },
  { label: 'logMinimal', code: 'logMinimal(msg);' },
  { label: 'logRowlevel', code: 'logRowlevel(msg);' },
  { label: 'logSummary', code: 'logSummary(msg);' },
  {
    label: 'incrementLinesInput',
    code: 'long incrementLinesInput = incrementLinesInput();',
  },
  {
    label: 'incrementLinesOutput',
    code: 'long incrementLinesOutput = incrementLinesOutput();',
  },
  {
    label: 'incrementLinesRead',
    code: 'long incrementLinesRead = incrementLinesRead();',
  },
  {
    label: 'incrementLinesRejected',
    code: 'long incrementLinesRejected = incrementLinesRejected();',
  },
  {
    label: 'incrementLinesSkipped',
    code: 'long incrementLinesSkipped = incrementLinesSkipped();',
  },
  {
    label: 'incrementLinesWritten',
    code: 'long incrementLinesWritten = incrementLinesWritten();',
  },
  { label: 'getLinesInput', code: 'long getLinesInput = getLinesInput();' },
  { label: 'getLinesOutput', code: 'long getLinesOutput = getLinesOutput();' },
  { label: 'getLinesRead', code: 'long getLinesRead = getLinesRead();' },
  {
    label: 'getLinesRejected',
    code: 'long getLinesRejected = getLinesRejected();',
  },
  {
    label: 'getLinesSkipped',
    code: 'long getLinesSkipped = getLinesSkipped();',
  },
  {
    label: 'getLinesUpdated',
    code: 'long getLinesUpdated = getLinesUpdated();',
  },
  {
    label: 'getLinesWritten',
    code: 'long getLinesWritten = getLinesWritten();',
  },
  { label: 'getProcessed', code: 'long getProcessed = getProcessed();' },
  { label: 'getStatus', code: 'StepExecutionStatus getStatus = getStatus();' },
  {
    label: 'getStatusDescription',
    code: 'String getStatusDescription = getStatusDescription();',
  },
  {
    label: 'decrementLinesRead',
    code: 'long decrementLinesRead = decrementLinesRead();',
  },
  {
    label: 'decrementLinesWritten',
    code: 'long decrementLinesWritten = decrementLinesWritten();',
  },
  { label: 'setLinesInput', code: 'setLinesInput(newLinesInputValue);' },
  { label: 'setLinesOutput', code: 'setLinesOutput(newLinesOutputValue);' },
  { label: 'setLinesRead', code: 'setLinesRead(newLinesReadValue);' },
  { label: 'setLinesRejected', code: 'setLinesRejected(linesRejected);' },
  { label: 'setLinesSkipped', code: 'setLinesSkipped(newLinesSkippedValue);' },
  { label: 'setLinesUpdated', code: 'setLinesUpdated(newLinesUpdatedValue);' },
  { label: 'setLinesWritten', code: 'setLinesWritten(newLinesWrittenValue);' },
];

function getCode(key: null | string): string {
  if (!key) return '';
  const found = mappings.find((m) => m.label === key);
  return found ? found.code : '';
}

function openHelpDialog() {
  helpDialogVisible.value = true;
}

function buildSourceFieldTree(): TreeNode[] {
  return sourceFields.value.map((f) => ({ label: f }));
}

// ─── 输出字段表操作 ───────────────────────────────────────────────────────────

function addOutputField() {
  form.outputFields.push({
    field: null,
    category: 'String',
    lengthValue: -1,
    accuracy: -1,
  });
}

function deleteOutputField(index: number) {
  form.outputFields.splice(index, 1);
}

// ─── Java 参数表操作 ─────────────────────────────────────────────────────────

function addJavaParam() {
  form.javaParams.push({ tag: null, value: null, description: null });
}

function deleteJavaParam(index: number) {
  form.javaParams.splice(index, 1);
}

// ─── 信息步骤表操作 ───────────────────────────────────────────────────────────

function addInfoStep() {
  form.infoSteps.push({ tag: null, step: null, description: null });
}

function deleteInfoStep(index: number) {
  form.infoSteps.splice(index, 1);
}

// ─── 目标步骤表操作 ───────────────────────────────────────────────────────────

function addTargetStep() {
  form.targetSteps.push({ tag: null, step: null, description: null });
}

function deleteTargetStep(index: number) {
  form.targetSteps.splice(index, 1);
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
        <ElFormItem label="步骤名称" required>
          <ElInput v-model="form.name" placeholder="请输入步骤名称" />
        </ElFormItem>
        <ElFormItem label="Java 代码">
          <div class="flex w-full flex-col gap-2">
            <CodeEditor v-model="form.script" class="w-full" language="java" />
            <div>
              <ElButton size="small" @click="openHelpDialog">
                查看帮助
              </ElButton>
            </div>
          </div>
        </ElFormItem>
      </ElTabPane>

      <!-- 输出字段 -->
      <ElTabPane label="输出字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addOutputField">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.outputFields" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteOutputField($index)"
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
        </ElTable>
      </ElTabPane>

      <!-- Java 参数 -->
      <ElTabPane label="参数" name="javaParams">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addJavaParam">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.javaParams" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteJavaParam($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="标签" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.tag" placeholder="标签" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="值" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.value" placeholder="值" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="描述" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.description"
                placeholder="描述"
                size="small"
              />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- 信息步骤 -->
      <ElTabPane label="信息步骤" name="infoStep">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addInfoStep">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.infoSteps" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteInfoStep($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="标签" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.tag" placeholder="标签" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="步骤" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.step"
                class="w-full"
                placeholder="选择步骤"
                size="small"
              >
                <ElOption
                  v-for="opt in previousStepOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="描述" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.description"
                placeholder="描述"
                size="small"
              />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- 目标步骤 -->
      <ElTabPane label="目标步骤" name="targetStep">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addTargetStep">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.targetSteps" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteTargetStep($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="标签" min-width="120">
            <template #default="{ row }">
              <ElInput v-model="row.tag" placeholder="标签" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="步骤" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.step"
                class="w-full"
                placeholder="选择步骤"
                size="small"
              >
                <ElOption
                  v-for="opt in nextStepOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="描述" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.description"
                placeholder="描述"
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

    <!-- 帮助对话框 -->
    <ElDialog
      v-model="helpDialogVisible"
      title="Java 类参考文档"
      top="5vh"
      width="90%"
    >
      <ElTabs v-model="helpDialogTab">
        <ElTabPane label="API 参考" name="function">
          <div class="grid grid-cols-5 gap-x-3 gap-y-2">
            <div class="col-span-2">
              <ElTree
                :data="functions"
                :props="{ label: 'label', children: 'children' }"
                highlight-current
                node-key="label"
                @node-click="
                  (data: TreeNode) => (selectedFunction = data.label)
                "
              />
            </div>
            <div class="col-span-3">
              <pre class="overflow-auto rounded bg-gray-50 p-4 text-sm">{{
                getCode(selectedFunction)
              }}</pre>
            </div>
          </div>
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
