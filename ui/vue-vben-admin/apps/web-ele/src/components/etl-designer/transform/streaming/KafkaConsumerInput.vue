<script lang="ts" setup>
/**
 * KafkaConsumerInput — Kafka 消费者输入步骤
 *
 * 从 Kafka Topic 消费消息，支持配置 Consumer Group、批次参数、
 * SSL 选项、字段映射和依赖转换选择。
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

import ShellSelectDialog from '../../base/ShellSelectDialog.vue';
import { useFormHydration, useParallelCheck } from '../../composables';
import { decompressXml } from '../../composables/useGraphSerialize';

interface TopicRow {
  topic: null | string;
}

interface FieldRow {
  category: string;
  inputName: string;
  outputName: string;
}

interface OptionRow {
  name: string;
  value: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  nextSteps?: StepNode[];
  shellContext?: ShellContext;
}

const props = defineProps<Props>();

const defaultFields: FieldRow[] = [
  { category: 'String', inputName: 'key', outputName: 'Key' },
  { category: 'String', inputName: 'message', outputName: 'Message' },
  { category: 'String', inputName: 'topic', outputName: 'Topic' },
  { category: 'Integer', inputName: 'partition', outputName: 'Partition' },
  { category: 'Integer', inputName: 'offset', outputName: 'Offset' },
  { category: 'Integer', inputName: 'timestamp', outputName: 'Timestamp' },
];

const defaultOptions: OptionRow[] = [
  { name: 'auto.offset.reset', value: 'latest' },
  { name: 'ssl.key.password', value: null },
  { name: 'ssl.keystore.location', value: null },
  { name: 'ssl.keystore.password', value: null },
  { name: 'ssl.truststore.location', value: null },
  { name: 'ssl.truststore.password', value: null },
];

const form = useFormHydration(
  {
    batches: 1,
    commitMode: 'record',
    consumerGroup: '',
    distribute: true,
    duration: 10_000,
    fields: [...defaultFields] as FieldRow[],
    name: '',
    options: [...defaultOptions] as OptionRow[],
    parallel: 1,
    records: 0,
    returnFieldByStep: null as null | string,
    returnFieldByStepValue: '' as string,
    servers: '',
    shellId: null as null | number,
    shellName: '',
    topics: [] as TopicRow[],
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));

const fieldCategories = ['String', 'Integer', 'Binary', 'Number'];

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
    const dataNodes = [...xmlDocument.querySelectorAll('data')];
    for (const dataNode of dataNodes) {
      const cell = [...dataNode.children].find(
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

async function selectShell(shell: {
  id: number;
  label: string;
  name?: string;
}) {
  form.shellId = shell.id;
  form.shellName = shell.name ?? shell.label;
  await loadDependencySteps(shell.id);
}

// ─── 下一步骤选项（用于 "从步骤获取字段信息"） ──────────────────────────────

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

onMounted(() => {
  if (form.shellId) {
    void loadDependencySteps(form.shellId);
  }
});

// ─── Topic 操作 ──────────────────────────────────────────────────────────────

function addTopic() {
  form.topics.push({ topic: null });
}

function deleteTopic(index: number) {
  form.topics.splice(index, 1);
}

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
    <ElTabs model-value="basic">
      <!-- 基础 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem hint="host:port,host:port..." label="Bootstrap Servers">
            <ElInput
              v-model="form.servers"
              placeholder="host:port,host:port..."
            />
          </ElFormItem>
          <ElFormItem label="转换">
            <ElInput v-model="form.shellName" placeholder="选择转换" readonly>
              <template #append>
                <ElButton @click="shellDialogVisible = true">搜索</ElButton>
              </template>
            </ElInput>
          </ElFormItem>
          <ElFormItem label="Consumer Group">
            <ElInput
              v-model="form.consumerGroup"
              placeholder="Consumer group"
            />
          </ElFormItem>
          <ElFormItem label="消费时长(ms)">
            <ElInputNumber
              v-model="form.duration"
              :min="0"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="记录数">
            <ElInputNumber
              v-model="form.records"
              :min="0"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="最大批次">
            <ElInputNumber
              v-model="form.batches"
              :min="1"
              class="!w-full"
              controls-position="right"
            />
          </ElFormItem>
          <ElFormItem label="提交模式">
            <ElRadioGroup v-model="form.commitMode">
              <ElRadio value="record">单条读取提交</ElRadio>
              <ElRadio value="batch">批次提交</ElRadio>
            </ElRadioGroup>
          </ElFormItem>
        </div>
        <!-- Topic 列表 -->
        <div class="mb-2 flex items-center justify-between">
          <span class="text-sm font-medium">Topic 列表</span>
          <ElButton size="small" type="primary" @click="addTopic">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.topics" border class="w-full" size="small">
          <ElTableColumn align="center" label="操作" width="60">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteTopic($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="Topic" min-width="200">
            <template #default="{ row }">
              <ElInput
                v-model="row.topic"
                placeholder="Topic 名称"
                size="small"
              />
            </template>
          </ElTableColumn>
        </ElTable>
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

      <!-- 选项 -->
      <ElTabPane label="选项" name="options">
        <ElTable :data="form.options" border class="w-full" size="small">
          <ElTableColumn label="名称" prop="name" width="200" />
          <ElTableColumn label="值" min-width="200">
            <template #default="{ row }">
              <ElInput v-model="row.value" size="small" />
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
            controls-position="right"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>

    <ShellSelectDialog
      v-model="shellDialogVisible"
      :parent-id="props.shellContext?.parentId"
      :project-id="props.shellContext?.projectId"
      category="2"
      empty-text="暂无可用转换"
      title="选择转换"
      @select="selectShell"
    />
  </div>
</template>
