<script lang="ts" setup>
import type { FormInstance, FormRules } from 'element-plus';

import { computed, reactive, ref, watch } from 'vue';

import { ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElMessage } from 'element-plus';

import { changePasswordApi } from '#/api';

defineOptions({ name: 'ChangePasswordDialog' });

const props = defineProps<{ modelValue: boolean }>();
const emit = defineEmits<{ 'update:modelValue': [value: boolean] }>();

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val),
});

const formRef = ref<FormInstance>();
const loading = ref(false);

const form = reactive({
  oldPassword: '',
  password: '',
  confirmPassword: '',
});

const rules: FormRules = {
  oldPassword: [{ message: '请输入当前密码', required: true, trigger: 'blur' }],
  password: [
    { message: '请输入新密码', required: true, trigger: 'blur' },
    { min: 6, message: '密码长度不能少于 6 位', trigger: 'blur' },
  ],
  confirmPassword: [
    { message: '请再次输入新密码', required: true, trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'));
        } else {
          callback();
        }
      },
      trigger: 'blur',
    },
  ],
};

watch(visible, (val) => {
  if (val) {
    form.oldPassword = '';
    form.password = '';
    form.confirmPassword = '';
    formRef.value?.clearValidate();
  }
});

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  try {
    await changePasswordApi({
      oldPassword: form.oldPassword,
      password: form.password,
    });
    ElMessage.success('密码修改成功');
    visible.value = false;
  } catch (error: any) {
    ElMessage.error(error?.message || '密码修改失败');
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改密码" width="420px" :close-on-click-modal="false">
    <ElForm ref="formRef" :model="form" :rules="rules" label-width="90px">
      <ElFormItem label="当前密码" prop="oldPassword">
        <ElInput
          v-model="form.oldPassword"
          type="password"
          placeholder="请输入当前密码"
          show-password
        />
      </ElFormItem>
      <ElFormItem label="新密码" prop="password">
        <ElInput
          v-model="form.password"
          type="password"
          placeholder="请输入新密码"
          show-password
        />
      </ElFormItem>
      <ElFormItem label="确认密码" prop="confirmPassword">
        <ElInput
          v-model="form.confirmPassword"
          type="password"
          placeholder="请再次输入新密码"
          show-password
          @keyup.enter="handleSubmit"
        />
      </ElFormItem>
    </ElForm>
    <template #footer>
      <ElButton @click="visible = false">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">
        确认
      </ElButton>
    </template>
  </ElDialog>
</template>
