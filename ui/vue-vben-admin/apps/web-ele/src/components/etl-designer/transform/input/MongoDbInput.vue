<script lang="ts" setup>
import type { StepNode } from '../../types';

import { toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import { useFormHydration, useParallelCheck } from '../../composables';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    host: '',
    port: '27017',
    database: '',
    collection: '',
    username: '',
    password: '',
    authenticateDB: '',
    mechanism: '',
    jsonQuery: '',
    fieldsName: '',
    jsonFieldName: '',
    outputJson: false,
    queryIsPipeline: false,
    executeForEachIncomingRow: false,
    connectTimeout: '0',
    socketTimeout: '0',
    ssl: false,
    replica: false,
    kerberos: false,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));

const mechanismOptions = [
  { label: '无', value: '' },
  { label: 'MONGODB-CR', value: 'MONGODB-CR' },
  { label: 'SCRAM-SHA-1', value: 'SCRAM-SHA-1' },
  { label: 'SCRAM-SHA-256', value: 'SCRAM-SHA-256' },
  { label: 'PLAIN', value: 'PLAIN' },
  { label: 'GSSAPI (Kerberos)', value: 'GSSAPI' },
];

function submitForm() {
  return { state: true, mxCellProperties: { ...form } };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="basic" class="step-tabs">
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>
          <ElFormItem label="主机">
            <ElInput v-model="form.host" placeholder="localhost" />
          </ElFormItem>
          <ElFormItem label="端口">
            <ElInput v-model="form.port" placeholder="27017" />
          </ElFormItem>
          <ElFormItem label="数据库">
            <ElInput v-model="form.database" placeholder="数据库名" />
          </ElFormItem>
          <ElFormItem label="集合">
            <ElInput v-model="form.collection" placeholder="collection 名" />
          </ElFormItem>
          <ElFormItem label="认证数据库">
            <ElInput v-model="form.authenticateDB" placeholder="admin" />
          </ElFormItem>
          <ElFormItem label="用户名">
            <ElInput v-model="form.username" placeholder="用户名" />
          </ElFormItem>
          <ElFormItem label="密码">
            <ElInput v-model="form.password" placeholder="密码" type="password" />
          </ElFormItem>
        </div>
      </ElTabPane>

      <ElTabPane label="查询配置" name="query">
        <ElFormItem label="JSON查询">
          <ElInput
            v-model="form.jsonQuery"
            type="textarea"
            :rows="5"
            placeholder='{ "status": "active" }'
          />
        </ElFormItem>
        <ElFormItem label="字段输出名">
          <ElInput v-model="form.fieldsName" placeholder="输出字段名（留空则自动推断）" />
        </ElFormItem>
        <ElFormItem label="JSON字段名">
          <ElInput v-model="form.jsonFieldName" placeholder="将完整文档输出为JSON的字段名" />
        </ElFormItem>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.outputJson">输出原始JSON</ElCheckbox>
          <ElCheckbox v-model="form.queryIsPipeline">查询是聚合管道</ElCheckbox>
          <ElCheckbox v-model="form.executeForEachIncomingRow">对每行输入执行</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="高级配置" name="advanced">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="认证机制">
            <ElSelect v-model="form.mechanism" class="w-full">
              <ElOption v-for="m in mechanismOptions" :key="m.value" :label="m.label" :value="m.value" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="连接超时(ms)">
            <ElInput v-model="form.connectTimeout" placeholder="0" />
          </ElFormItem>
          <ElFormItem label="Socket超时(ms)">
            <ElInput v-model="form.socketTimeout" placeholder="0" />
          </ElFormItem>
        </div>
        <div class="my-3 flex flex-wrap gap-4">
          <ElCheckbox v-model="form.ssl">使用SSL</ElCheckbox>
          <ElCheckbox v-model="form.replica">使用所有副本集成员</ElCheckbox>
          <ElCheckbox v-model="form.kerberos">Kerberos认证</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber v-model="form.parallel" :disabled="forbiddenParallel" :max="100" :min="1" />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
