<script lang="ts" setup>
import { toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
} from 'element-plus';

import { useFormHydration } from '../../composables';

interface SftpServerOption {
  host: string;
  id: string;
  label: string;
  port: number;
  username: string;
}

interface AttachmentDirOption {
  description: string;
  label: string;
  value: string;
}

interface Props {
  attachmentDirOptions?: AttachmentDirOption[];
  formData?: Record<string, any>;
  sftpServerOptions?: SftpServerOption[];
}

const props = withDefaults(defineProps<Props>(), {
  attachmentDirOptions: () => [],
  sftpServerOptions: () => [],
});

const compressionOptions = ['none', 'zlib'];

const form = useFormHydration(
  {
    attachmentDir: '',
    compression: 'none',
    createRemoteFolder: false,
    name: '',
    parallel: false,
    remoteDirectory: '',
    server: '',
    successWhenNoFile: false,
    wildcard: '',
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
    <div class="grid grid-cols-2 gap-x-4">
      <ElFormItem label="名称" required>
        <ElInput v-model="form.name" placeholder="请输入名称" />
      </ElFormItem>

      <ElFormItem label="附件目录">
        <ElSelect
          v-model="form.attachmentDir"
          class="w-full"
          clearable
          placeholder="请选择附件目录"
        >
          <ElOption
            v-for="opt in props.attachmentDirOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          >
            <span>{{ opt.label }}</span>
            <span class="text-muted-foreground ml-2 text-xs">
              相对路径: ${{ '{attachment.dir}' }}{{ opt.description }}
            </span>
          </ElOption>
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="通配符">
        <ElInput v-model="form.wildcard" placeholder="请输入通配符" />
      </ElFormItem>

      <ElFormItem label="SFTP服务器">
        <ElSelect
          v-model="form.server"
          class="w-full"
          clearable
          placeholder="请选择SFTP服务器"
        >
          <ElOption
            v-for="opt in props.sftpServerOptions"
            :key="opt.id"
            :label="opt.label"
            :value="opt.id"
          >
            <div class="flex items-center justify-between">
              <span>{{ opt.label }}</span>
              <span class="text-muted-foreground ml-2 text-xs">
                host: {{ opt.host }} | port: {{ opt.port }} | user:
                {{ opt.username }}
              </span>
            </div>
          </ElOption>
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="远程目录">
        <ElInput
          v-model="form.remoteDirectory"
          placeholder="请输入远程目录"
        />
      </ElFormItem>

      <ElFormItem label="压缩方式">
        <ElSelect
          v-model="form.compression"
          class="w-full"
          placeholder="请选择压缩方式"
        >
          <ElOption
            v-for="opt in compressionOptions"
            :key="opt"
            :label="opt"
            :value="opt"
          />
        </ElSelect>
      </ElFormItem>
    </div>

    <div class="mt-3 grid grid-cols-2 gap-3 md:grid-cols-2">
      <ElCheckbox v-model="form.createRemoteFolder">
        创建远程目录
      </ElCheckbox>
      <ElCheckbox v-model="form.successWhenNoFile">
        无文件时视为成功
      </ElCheckbox>
      <ElCheckbox v-model="form.parallel"> 并行执行 </ElCheckbox>
    </div>
  </div>
</template>
