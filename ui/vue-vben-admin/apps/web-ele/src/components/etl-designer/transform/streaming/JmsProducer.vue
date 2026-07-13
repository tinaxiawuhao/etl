<script lang="ts" setup>
/**
 * JmsProducer — JMS 消息生产者
 *
 * 支持 Active MQ / IBM MQ 连接，QUEUE / TOPIC 目标类型，
 * 以及消息选项和属性配置。
 */

import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElFormItem,
  ElInput,
  ElOption,
  ElRadio,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  useFormHydration,
  useParallelCheck,
  useSourceFields,
} from '../../composables';

interface OptionRow {
  name: string;
  value: null | string;
}

interface ParamRow {
  name: null | string;
  value: null | string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const defaultOptions: OptionRow[] = [
  { name: 'DISABLE_MESSAGE_ID', value: null },
  { name: 'DISABLE_MESSAGE_TIMESTAMP', value: null },
  { name: 'DELIVERY_MODE', value: null },
  { name: 'PRIORITY', value: null },
  { name: 'TIME_TO_LIVE', value: null },
  { name: 'DELIVERY_DELAY', value: null },
  { name: 'JMS_CORRELATION_ID', value: null },
  { name: 'JMS_TYPE', value: null },
];

const form = useFormHydration(
  {
    connection: '' as string,
    destinationName: '',
    destinationType: '' as string,
    distribute: true,
    messageField: '' as string,
    name: '',
    options: [...defaultOptions] as OptionRow[],
    parameters: [] as ParamRow[],
    parallel: 1,
    password: '',
    url: '',
    username: '',
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const sourceFieldOptions =
  // 将 string[] 转为 {label, value}[] 给 ElSelect
  sourceFields;

function addParameter() {
  form.parameters.push({ name: null, value: null });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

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

          <ElFormItem label="JMS URL">
            <ElInput v-model="form.url" placeholder="JMS URL" />
          </ElFormItem>

          <ElFormItem label="消息名称">
            <ElInput v-model="form.destinationName" placeholder="消息名称" />
          </ElFormItem>

          <ElFormItem label="消息字段">
            <ElSelect
              v-model="form.messageField"
              clearable
              filterable
              placeholder="选择上游字段"
            >
              <ElOption
                v-for="f in sourceFieldOptions"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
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
              <ElRadio value="ACTIVEMQ">Active MQ</ElRadio>
              <ElRadio value="ACTIVEMQ5">Active MQ5</ElRadio>
              <ElRadio value="WEBSPHERE">IBM MQ</ElRadio>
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

      <!-- 属性 -->
      <ElTabPane label="属性列表" name="property">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addParameter">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.parameters" border class="w-full" size="small">
          <ElTableColumn align="center" label="操作" width="60">
            <template #default="{ $index }">
              <ElButton
                circle
                size="small"
                type="danger"
                @click="deleteParameter($index)"
              >
                <span class="text-xs">-</span>
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="名称" min-width="180">
            <template #default="{ row }">
              <ElInput v-model="row.name" placeholder="属性名" size="small" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="值" min-width="180">
            <template #default="{ row }">
              <ElInput v-model="row.value" placeholder="属性值" size="small" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- 运行参数 -->
      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInput
            :disabled="forbiddenParallel"
            :min="1"
            type="number"
            v-model.number="form.parallel"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
