<script lang="ts" setup>
import type { StepNode } from '../../types';
import { computed, toRef } from 'vue';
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
  useKettleOptions,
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
    urlField: '',
    method: 'GET',
    methodInStream: false,
    methodField: '',
    body: '',
    applicationType: 'TEXT PLAIN',
    resultFieldName: '',
    statusFieldName: '',
    costTimeField: '',
    responseHeaderField: '',
    login: '',
    password: '',
    preemptive: false,
    proxyHost: '',
    proxyPort: '',
    headers: [] as Array<{ field: string | null; name: string | null }>,
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const { values: methods } = useKettleOptions('rest.http-methods');
const { values: applicationTypes } = useKettleOptions('rest.application-types');

const isBodyDisabled = computed(() => {
  return !['POST', 'PUT', 'PATCH'].includes(form.method);
});

function addHeader() {
  form.headers.push({ field: null, name: null });
}

function deleteHeader(index: number) {
  form.headers.splice(index, 1);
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
            <ElFormItem label="URL字段">
              <ElSelect
                v-model="form.urlField"
                clearable
                class="w-full"
                filterable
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
            <ElFormItem label="HTTP方法">
              <ElSelect
                v-model="form.method"
                clearable
                class="w-full"
                placeholder="选择方法"
              >
                <ElOption v-for="m in methods" :key="m" :label="m" :value="m" />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="Body">
              <ElSelect
                v-model="form.body"
                clearable
                class="w-full"
                filterable
                :disabled="isBodyDisabled"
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
            <ElFormItem label="Application Type">
              <ElSelect
                v-model="form.applicationType"
                clearable
                class="w-full"
                :disabled="isBodyDisabled"
                placeholder="选择类型"
              >
                <ElOption
                  v-for="t in applicationTypes"
                  :key="t"
                  :label="t"
                  :value="t"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="结果字段名">
              <ElInput
                v-model="form.resultFieldName"
                placeholder="结果字段名"
              />
            </ElFormItem>
            <ElFormItem label="HTTP状态字段">
              <ElInput
                v-model="form.statusFieldName"
                placeholder="HTTP状态字段"
              />
            </ElFormItem>
            <ElFormItem label="响应时间字段">
              <ElInput
                v-model="form.costTimeField"
                placeholder="响应时间字段"
              />
            </ElFormItem>
            <ElFormItem label="响应头字段">
              <ElInput
                v-model="form.responseHeaderField"
                placeholder="响应头字段"
              />
            </ElFormItem>
          </div>
        </div>
      </ElTabPane>

      <ElTabPane label="认证" name="auth">
        <div>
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
          </div>
          <ElCheckbox v-model="form.preemptive">抢先认证</ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="请求头" name="header">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addHeader"
            >添加</ElButton
          >
        </div>
        <ElTable :data="form.headers" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteHeader($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.field" size="small" placeholder="字段" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="名称" min-width="150">
            <template #default="{ row }">
              <ElInput v-model="row.name" size="small" placeholder="名称" />
            </template>
          </ElTableColumn>
        </ElTable>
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
