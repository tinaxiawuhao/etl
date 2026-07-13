<script lang="ts" setup>
/**
 * JmsConsumer — JMS 消息消费者
 *
 * 支持 Active MQ / IBM MQ 连接，QUEUE / TOPIC 目标类型，
 * 批次消费配置和字段映射。
 */

import type { ShellContext, StepNode } from '../../types';

import { onMounted, ref, toRef } from 'vue';

import {
  ElButton,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElOption,
  ElRadio,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import { fetchShellContentApi } from '#/api/shell';

import { useFormHydration, useParallelCheck } from '../../composables';
import { decompressXml } from '../../composables/useGraphSerialize';
import ShellSelectDialog from '../../base/ShellSelectDialog.vue';

interface FieldRow {
  category: string;
  inputName: string;
  outputName: string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  nextSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const defaultFields: FieldRow[] = [
  { category: 'String', inputName: 'message', outputName: 'message' },
  { category: 'String', inputName: 'destination', outputName: 'destination' },
  { category: 'String', inputName: 'messageId', outputName: 'messageId' },
  {
    category: 'Integer',
    inputName: 'jmsTimestamp',
    outputName: 'jmsTimestamp',
  },
  {
    category: 'Integer',
    inputName: 'jmsRedelivered',
    outputName: 'jmsRedelivered',
  },
];

const form = useFormHydration(
  {
    batches: 1,
    connection: '' as string,
    destinationName: '',
    destinationType: '' as string,
    distribute: true,
    duration: 10_000,
    fields: [...defaultFields] as FieldRow[],
    messageField: null as null | string,
    name: '',
    parallel: 1,
    password: '',
    records: 0,
    returnFieldByStep: null as null | string,
    returnFieldByStepValue: '' as string,
    shellId: null as null | number,
    shellName: '',
    timeout: 0,
    url: '',
    username: '',
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));

const fieldCategories = ['String', 'Integer', 'Binary', 'Number'];

// ─── 下一步骤选项 ────────────────────────────────────────────────────────────

const nextStepOptions = ref<Array<{ label: string; value: number | string }>>(
  [],
);

function setStepName() {
  for (const item of nextStepOptions.value) {
    if (item.value === form.returnFieldByStepValue) {
      form.returnFieldByStep = item.label;
    }
  }
}

// ─── 转换选择对话框 ──────────────────────────────────────────────────────────

const shellDialogVisible = ref(false);

async function loadDependencySteps(shellId: number) {
  nextStepOptions.value = [];
  try {
    const compressedXml = await fetchShellContentApi(shellId);
    if (!compressedXml) return;
    const xml = decompressXml(compressedXml);
    const xmlDocument = window.mxUtils.parseXml(xml);
    if (xmlDocument.documentElement?.nodeName !== 'mxGraphModel') return;

    const options: Array<{ label: string; value: number | string }> = [];
    const dataNodes = Array.from(xmlDocument.getElementsByTagName('data'));
    for (const dataNode of dataNodes) {
      const cell = Array.from(dataNode.children).find(
        (child) =>
          child.tagName === 'mxCell' && child.getAttribute('vertex') === '1',
      );
      if (cell) {
        options.push({
          label: dataNode.getAttribute('title') ?? '',
          value: cell.getAttribute('id') ?? dataNode.getAttribute('id') ?? '',
        });
      }
    }
    nextStepOptions.value = options;
  } catch {
    nextStepOptions.value = [];
    ElMessage.error('加载转换步骤失败');
  }
}

async function selectShell(shell: { id: number; label: string; name?: string }) {
  form.shellId = shell.id;
  form.shellName = shell.name ?? shell.label;
  await loadDependencySteps(shell.id);
}

onMounted(() => {
  if (form.shellId) {
    void loadDependencySteps(form.shellId);
  }
});

// ─── 提交 ────────────────────────────────────────────────────────────────────

function submitForm() {
  return {
    mxCellProperties: { ...form },
    state: true,
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="main">
      <!-- 主体 -->
      <ElTabPane label="主体" name="main">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>

          <ElFormItem label="转换">
            <ElInput v-model="form.shellName" placeholder="选择转换" readonly>
              <template #append>
                <ElButton @click="shellDialogVisible = true">搜索</ElButton>
              </template>
            </ElInput>
          </ElFormItem>

          <ElFormItem label="JMS URL">
            <ElInput v-model="form.url" placeholder="JMS URL" />
          </ElFormItem>

          <ElFormItem label="消息名称">
            <ElInput v-model="form.destinationName" placeholder="消息名称" />
          </ElFormItem>

          <ElFormItem label="用户名">
            <ElInput v-model="form.username" placeholder="用户名" />
          </ElFormItem>
          <ElFormItem label="密码">
            <ElInput
              v-model="form.password"
              placeholder="密码"
              show-password
              type="password"
            />
          </ElFormItem>

          <ElFormItem label="连接类型">
            <ElRadioGroup v-model="form.connection">
              <ElRadio value="amq">Active MQ</ElRadio>
              <ElRadio value="ibm">IBM MQ</ElRadio>
            </ElRadioGroup>
          </ElFormItem>

          <ElFormItem label="目标类型">
            <ElRadioGroup v-model="form.destinationType">
              <ElRadio value="QUEUE">QUEUE</ElRadio>
              <ElRadio value="TOPIC">TOPIC</ElRadio>
            </ElRadioGroup>
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 批量 -->
      <ElTabPane label="批量" name="batch">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="每批次持续时间">
            <ElInputNumber
              v-model="form.duration"
              :min="0"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="每批次处理条数">
            <ElInputNumber
              v-model="form.records"
              :min="0"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="每批次最大并行数">
            <ElInputNumber
              v-model="form.batches"
              :min="1"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="超时设置(ms)">
            <ElInputNumber
              v-model="form.timeout"
              :min="0"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 字段 -->
      <ElTabPane label="字段" name="fields">
        <ElTable :data="form.fields" border class="mb-2 w-full" size="small">
          <ElTableColumn label="输入字段" prop="inputName" width="150" />
          <ElTableColumn label="输出字段" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.outputName" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="类型" width="140">
            <template #default="{ row }">
              <ElSelect v-model="row.category" size="small">
                <ElOption
                  v-for="c in fieldCategories"
                  :key="c"
                  :label="c"
                  :value="c"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>

        <ElFormItem label="从步骤获取字段信息">
          <ElSelect
            v-model="form.returnFieldByStepValue"
            clearable
            placeholder="选择步骤"
            @change="setStepName"
          >
            <ElOption
              v-for="s in nextStepOptions"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </ElSelect>
        </ElFormItem>
      </ElTabPane>

      <!-- 运行参数 -->
      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber
            v-model="form.parallel"
            :disabled="forbiddenParallel"
            :max="100"
            :min="1"
            controls-position="right"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>

    <ShellSelectDialog
      v-model="shellDialogVisible"
      category="2"
      empty-text="暂无可用转换"
      :parent-id="props.shellContext?.parentId"
      :project-id="props.shellContext?.projectId"
      title="选择转换"
      @select="selectShell"
    />
  </div>
</template>
