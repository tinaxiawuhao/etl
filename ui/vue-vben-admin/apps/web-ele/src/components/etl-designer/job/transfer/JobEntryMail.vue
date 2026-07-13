<script lang="ts" setup>
import { toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import { useFormHydration } from '../../composables';

interface Props {
  formData?: Record<string, any>;
}

const props = defineProps<Props>();

const secureConnectionTypes = ['SSL', 'TLS'];

const form = useFormHydration(
  {
    authenticationPassword: '',
    authenticationUser: '',
    comment: '',
    contactPerson: '',
    contactPhone: '',
    destination: '',
    destinationBCc: '',
    destinationCc: '',
    includeDate: false,
    includingFiles: false,
    name: '',
    onlySendComment: false,
    parallel: false,
    port: '',
    replyAddress: '',
    replyName: '',
    replyToAddresses: '',
    secureConnectionType: '',
    server: '',
    subject: '',
    useHTML: false,
    usingAuthentication: false,
    usingSecureAuthentication: false,
  },
  toRef(props, 'formData'),
);

function submitForm() {
  return { state: true, mxCellProperties: { ...form } };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- ── 基础信息 ── -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称" required>
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>

          <ElFormItem label="收件人">
            <ElInput v-model="form.destination" placeholder="请输入收件人" />
          </ElFormItem>

          <ElFormItem label="抄送">
            <ElInput v-model="form.destinationCc" placeholder="请输入抄送" />
          </ElFormItem>

          <ElFormItem label="密送">
            <ElInput
              v-model="form.destinationBCc"
              placeholder="请输入密送"
            />
          </ElFormItem>

          <ElFormItem label="回复地址">
            <ElInput
              v-model="form.replyAddress"
              placeholder="请输入回复地址"
            />
          </ElFormItem>

          <ElFormItem label="回复名称">
            <ElInput v-model="form.replyName" placeholder="请输入回复名称" />
          </ElFormItem>

          <ElFormItem label="回复地址列表">
            <ElInput
              v-model="form.replyToAddresses"
              placeholder="请输入回复地址列表"
            />
          </ElFormItem>

          <ElFormItem label="联系人">
            <ElInput
              v-model="form.contactPerson"
              placeholder="请输入联系人"
            />
          </ElFormItem>

          <ElFormItem label="联系电话">
            <ElInput
              v-model="form.contactPhone"
              placeholder="请输入联系电话"
            />
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- ── 服务器 ── -->
      <ElTabPane label="服务器" name="server">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="邮件服务器">
            <ElInput v-model="form.server" placeholder="请输入服务器地址" />
          </ElFormItem>

          <ElFormItem label="端口">
            <ElInput v-model="form.port" placeholder="请输入端口" />
          </ElFormItem>

          <div class="md:col-span-2">
            <ElCheckbox v-model="form.usingAuthentication">
              使用认证
            </ElCheckbox>
          </div>

          <ElFormItem label="认证用户">
            <ElInput
              v-model="form.authenticationUser"
              :disabled="!form.usingAuthentication"
              placeholder="请输入用户名"
            />
          </ElFormItem>

          <ElFormItem label="认证密码">
            <ElInput
              v-model="form.authenticationPassword"
              :disabled="!form.usingAuthentication"
              placeholder="请输入密码"
              show-password
              type="password"
            />
          </ElFormItem>

          <ElFormItem label="安全连接类型">
            <ElSelect
              v-model="form.secureConnectionType"
              :disabled="!form.usingSecureAuthentication"
              class="w-full"
              placeholder="请选择安全连接类型"
            >
              <ElOption
                v-for="t in secureConnectionTypes"
                :key="t"
                :label="t"
                :value="t"
              />
            </ElSelect>
          </ElFormItem>

          <div class="flex items-center">
            <ElCheckbox v-model="form.usingSecureAuthentication">
              使用安全认证
            </ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- ── 内容 ── -->
      <ElTabPane label="内容" name="content">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem class="md:col-span-2" label="主题">
            <ElInput v-model="form.subject" placeholder="请输入邮件主题" />
          </ElFormItem>

          <ElFormItem class="md:col-span-2" label="正文">
            <ElInput
              v-model="form.comment"
              :rows="5"
              placeholder="请输入邮件正文"
              type="textarea"
            />
          </ElFormItem>
        </div>

        <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
          <ElCheckbox v-model="form.includeDate"> 包含日期 </ElCheckbox>
          <ElCheckbox v-model="form.useHTML"> 使用HTML </ElCheckbox>
          <ElCheckbox v-model="form.includingFiles"> 包含附件 </ElCheckbox>
          <ElCheckbox v-model="form.onlySendComment"> 仅发送正文 </ElCheckbox>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
