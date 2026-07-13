<script lang="ts" setup>
import type { StepNode } from '../../types';

import { computed, toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
  ElTabPane,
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
    to: '',
    cc: '',
    bcc: '',
    fromName: '',
    fromMail: '',
    replyTo: '',
    contact: '',
    phoneNo: '',
    smtp: '',
    port: '',
    username: '',
    useAuth: false,
    password: '',
    useSafeMode: false,
    safeMode: '',
    useDate: false,
    onlyText: false,
    useHtml: false,
    usePriority: false,
    priority: '',
    important: '',
    sensitivity: '',
    subject: '',
    text: '',
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

/** 将上游字段名列表转为 ElSelect 选项数组 */
const fieldOptions = computed(() =>
  sourceFields.value.map((f) => ({ label: f, value: f })),
);

const safeModes = [
  { label: 'SSL', value: 'SSL' },
  { label: 'TLS', value: 'TLS' },
];

const priorities = [
  { label: 'low', value: 'low' },
  { label: 'normal', value: 'normal' },
  { label: 'high', value: 'high' },
];

const importants = [
  { label: 'low', value: 'low' },
  { label: 'normal', value: 'normal' },
  { label: 'high', value: 'high' },
];

const sensitivities = [
  { label: 'normal', value: 'normal' },
  { label: 'personal', value: 'personal' },
  { label: 'private', value: 'private' },
  { label: 'confidential', value: 'confidential' },
];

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
          <ElFormItem label="步骤名称" required class="col-span-2">
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="目的地址">
            <ElSelect
              v-model="form.to"
              clearable
              filterable
              placeholder="请选择目的地址字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="抄送">
            <ElSelect
              v-model="form.cc"
              clearable
              filterable
              placeholder="请选择抄送字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="密送">
            <ElSelect
              v-model="form.bcc"
              clearable
              filterable
              placeholder="请选择密送字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="发送人名称">
            <ElSelect
              v-model="form.fromName"
              clearable
              filterable
              placeholder="请选择发送人名称字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="发送人地址">
            <ElSelect
              v-model="form.fromMail"
              clearable
              filterable
              placeholder="请选择发送人地址字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="回复地址">
            <ElSelect
              v-model="form.replyTo"
              clearable
              filterable
              placeholder="请选择回复地址字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="联系人">
            <ElSelect
              v-model="form.contact"
              clearable
              filterable
              placeholder="请选择联系人字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="联系电话">
            <ElSelect
              v-model="form.phoneNo"
              clearable
              filterable
              placeholder="请选择联系电话字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 服务器配置 -->
      <ElTabPane label="服务器" name="server">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="SMTP地址">
            <ElSelect
              v-model="form.smtp"
              clearable
              filterable
              placeholder="请选择SMTP地址字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="端口">
            <ElSelect
              v-model="form.port"
              clearable
              filterable
              placeholder="请选择端口字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="用户名">
            <ElSelect
              v-model="form.username"
              clearable
              filterable
              placeholder="请选择用户名字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="密码">
            <ElSelect
              v-model="form.password"
              clearable
              filterable
              placeholder="请选择密码字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="安全连接类型">
            <ElSelect
              v-model="form.safeMode"
              :disabled="!form.useSafeMode"
              clearable
              placeholder="请选择安全连接类型"
            >
              <ElOption
                v-for="opt in safeModes"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <div class="col-span-2 flex gap-6">
            <ElCheckbox v-model="form.useAuth">使用认证</ElCheckbox>
            <ElCheckbox v-model="form.useSafeMode">使用安全连接</ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- 邮件内容 -->
      <ElTabPane label="内容" name="content">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="优先级">
            <ElSelect
              v-model="form.priority"
              :disabled="!form.usePriority"
              clearable
              placeholder="请选择优先级"
            >
              <ElOption
                v-for="opt in priorities"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="重要程度">
            <ElSelect
              v-model="form.important"
              :disabled="!form.usePriority"
              clearable
              placeholder="请选择重要程度"
            >
              <ElOption
                v-for="opt in importants"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="敏感性">
            <ElSelect
              v-model="form.sensitivity"
              :disabled="!form.usePriority"
              clearable
              placeholder="请选择敏感性"
            >
              <ElOption
                v-for="opt in sensitivities"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="主题">
            <ElSelect
              v-model="form.subject"
              clearable
              filterable
              placeholder="请选择主题字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="正文">
            <ElSelect
              v-model="form.text"
              clearable
              filterable
              placeholder="请选择正文字段"
            >
              <ElOption
                v-for="opt in fieldOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>
          <div class="col-span-2 flex flex-wrap gap-6">
            <ElCheckbox v-model="form.useDate">在消息中包含日期</ElCheckbox>
            <ElCheckbox v-model="form.onlyText">只发送正文</ElCheckbox>
            <ElCheckbox v-model="form.useHtml">使用HTML格式</ElCheckbox>
            <ElCheckbox v-model="form.usePriority">管理优先级</ElCheckbox>
          </div>
        </div>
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
  </div>
</template>
