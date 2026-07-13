<script lang="ts" setup>
import { toRef } from 'vue';

import {
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElOption,
  ElSelect,
} from 'element-plus';

import { useFormHydration } from '../../composables';

interface FtpServerOption {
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
  ftpServerOptions?: FtpServerOption[];
}

const props = withDefaults(defineProps<Props>(), {
  attachmentDirOptions: () => [],
  ftpServerOptions: () => [],
});

const encodingOptions = [
  'US-ASCII',
  'ISO-8859-1',
  'UTF-8',
  'UTF-16BE',
  'UTF-16LE',
  'UTF-16',
];

const form = useFormHydration(
  {
    attachmentDir: '',
    binaryMode: false,
    controlEncoding: '',
    name: '',
    onlyPuttingNewFiles: false,
    parallel: false,
    remoteDirectory: '',
    remove: false,
    server: '',
    timeout: 0,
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

      <ElFormItem label="FTP服务器">
        <ElSelect
          v-model="form.server"
          class="w-full"
          clearable
          placeholder="请选择FTP服务器"
        >
          <ElOption
            v-for="opt in props.ftpServerOptions"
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

      <ElFormItem label="控制编码">
        <ElSelect
          v-model="form.controlEncoding"
          class="w-full"
          placeholder="请选择编码"
        >
          <ElOption
            v-for="enc in encodingOptions"
            :key="enc"
            :label="enc"
            :value="enc"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="超时时间(秒)">
        <ElInputNumber
          v-model="form.timeout"
          :min="0"
          class="w-full"
          controls-position="right"
        />
      </ElFormItem>
    </div>

    <div class="mt-3 grid grid-cols-2 gap-3 md:grid-cols-4">
      <ElCheckbox v-model="form.remove"> 上传后删除本地文件 </ElCheckbox>
      <ElCheckbox v-model="form.binaryMode"> 二进制模式 </ElCheckbox>
      <ElCheckbox v-model="form.onlyPuttingNewFiles">
        仅上传新文件
      </ElCheckbox>
      <ElCheckbox v-model="form.parallel"> 并行执行 </ElCheckbox>
    </div>
  </div>
</template>
