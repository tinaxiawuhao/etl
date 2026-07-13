<script lang="ts" setup>
import type { StepNode } from '../../types';
import { toRef } from 'vue';
import {
  ElButton,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
} from 'element-plus';
import {
  useFormHydration,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration({
  name: '',
  servers: '',
  clientId: '',
  topic: '',
  keyField: '',
  messageField: '',
  options: [
    { name: 'compression.type', value: 'none' },
    { name: 'ssl.key.password', value: '' },
    { name: 'ssl.keystore.location', value: '' },
    { name: 'ssl.keystore.password', value: '' },
    { name: 'ssl.truststore.location', value: '' },
    { name: 'ssl.truststore.password', value: '' },
  ] as Array<{ name: string | null; value: string | null }>,
  parallel: 1,
  distribute: true,
}, toRef(props, 'formData'));

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addOption() {
  form.options.push({ name: null, value: null });
}

function deleteOption(index: number) {
  form.options.splice(index, 1);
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
    <ElTabs model-value="basic" class="step-tabs">
      <ElTabPane label="基础配置" name="basic">
        <div>
          <div class="grid grid-cols-2 gap-x-4">
            <ElFormItem label="名称">
              <ElInput v-model="form.name" placeholder="请输入名称" />
            </ElFormItem>
            <ElFormItem label="Bootstrap Servers">
              <ElInput v-model="form.servers" placeholder="host:port,host:port..." />
            </ElFormItem>
            <ElFormItem label="Client ID">
              <ElInput v-model="form.clientId" placeholder="Client ID" />
            </ElFormItem>
            <ElFormItem label="Topic">
              <ElInput v-model="form.topic" placeholder="Topic" />
            </ElFormItem>
            <ElFormItem label="Key字段">
              <ElSelect v-model="form.keyField" clearable class="w-full" filterable placeholder="选择字段">
                <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="消息字段">
              <ElSelect v-model="form.messageField" clearable class="w-full" filterable placeholder="选择字段">
                <ElOption v-for="f in sourceFields" :key="f" :label="f" :value="f" />
              </ElSelect>
            </ElFormItem>
          </div>
        </div>
      </ElTabPane>

      <ElTabPane label="Kafka配置" name="options">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addOption">添加</ElButton>
        </div>
        <ElTable :data="form.options" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton link size="small" type="danger" @click="deleteOption($index)">删除</ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="名称" min-width="180">
            <template #default="{ row }">
              <ElInput v-model="row.name" size="small" placeholder="配置项名称" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="值" min-width="200">
            <template #default="{ row }">
              <ElInput v-model="row.value" size="small" placeholder="配置项值" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber v-model="form.parallel" :disabled="forbiddenParallel" :max="100" :min="1" />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
