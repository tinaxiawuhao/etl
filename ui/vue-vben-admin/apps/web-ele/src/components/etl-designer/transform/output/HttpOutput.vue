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

const form = useFormHydration(
  {
    name: '',
    url: '',
    urlInField: false,
    urlField: '',
    requestEntity: '',
    postAFile: false,
    resultFieldName: 'result',
    statusFieldName: 'http_status',
    costTimeField: '',
    responseHeaderField: '',
    login: '',
    password: '',
    proxyHost: '',
    proxyPort: '',
    socketTimeout: '30000',
    connectionTimeout: '10000',
    encoding: 'UTF-8',
    parameters: [] as Array<{ field: string; name: string }>,
    queryParameters: [] as Array<{ field: string; name: string }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

function addParameter() {
  form.parameters.push({ field: '', name: '' });
}

function deleteParameter(index: number) {
  form.parameters.splice(index, 1);
}

function addQueryParameter() {
  form.queryParameters.push({ field: '', name: '' });
}

function deleteQueryParameter(index: number) {
  form.queryParameters.splice(index, 1);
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
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>
          <ElFormItem label="URL">
            <ElInput
              v-model="form.url"
              :disabled="form.urlInField"
              placeholder="https://api.example.com/receive"
            />
          </ElFormItem>
          <ElFormItem label="URL来自字段">
            <ElCheckbox v-model="form.urlInField">动态URL</ElCheckbox>
          </ElFormItem>
          <ElFormItem v-if="form.urlInField" label="URL字段">
            <ElSelect
              v-model="form.urlField"
              clearable
              filterable
              class="w-full"
              placeholder="选择字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="请求体字段">
            <ElSelect
              v-model="form.requestEntity"
              clearable
              filterable
              class="w-full"
              placeholder="选择作为POST body的字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="上传文件">
            <ElCheckbox v-model="form.postAFile">以文件形式POST</ElCheckbox>
          </ElFormItem>
          <ElFormItem label="结果字段名">
            <ElInput v-model="form.resultFieldName" placeholder="结果字段名" />
          </ElFormItem>
          <ElFormItem label="HTTP状态字段">
            <ElInput v-model="form.statusFieldName" placeholder="HTTP状态字段" />
          </ElFormItem>
          <ElFormItem label="响应时间字段">
            <ElInput v-model="form.costTimeField" placeholder="响应时间字段" />
          </ElFormItem>
          <ElFormItem label="响应头字段">
            <ElInput
              v-model="form.responseHeaderField"
              placeholder="响应头字段"
            />
          </ElFormItem>
        </div>
      </ElTabPane>

      <ElTabPane label="POST参数" name="params">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addParameter">
            添加参数
          </ElButton>
        </div>
        <ElTable :data="form.parameters" border max-height="300" stripe>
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
          <ElTableColumn label="字段名" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.field"
                clearable
                filterable
                size="small"
                placeholder="选择上游字段"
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
          <ElTableColumn label="参数名" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.name" size="small" placeholder="参数名" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="Query参数" name="queryParams">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addQueryParameter">
            添加参数
          </ElButton>
        </div>
        <ElTable :data="form.queryParameters" border max-height="300" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteQueryParameter($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段名" min-width="150">
            <template #default="{ row }">
              <ElSelect
                v-model="row.field"
                clearable
                filterable
                size="small"
                placeholder="选择上游字段"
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
          <ElTableColumn label="参数名" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.name" size="small" placeholder="参数名" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <ElTabPane label="认证与代理" name="auth">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="用户名">
            <ElInput v-model="form.login" placeholder="用户名" />
          </ElFormItem>
          <ElFormItem label="密码">
            <ElInput
              v-model="form.password"
              placeholder="密码"
              type="password"
            />
          </ElFormItem>
          <ElFormItem label="代理主机">
            <ElInput v-model="form.proxyHost" placeholder="代理主机" />
          </ElFormItem>
          <ElFormItem label="代理端口">
            <ElInput v-model="form.proxyPort" placeholder="代理端口" />
          </ElFormItem>
          <ElFormItem label="Socket超时(ms)">
            <ElInput v-model="form.socketTimeout" placeholder="30000" />
          </ElFormItem>
          <ElFormItem label="连接超时(ms)">
            <ElInput v-model="form.connectionTimeout" placeholder="10000" />
          </ElFormItem>
          <ElFormItem label="编码">
            <ElInput v-model="form.encoding" placeholder="UTF-8" />
          </ElFormItem>
        </div>
      </ElTabPane>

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
  </div>
</template>
