<script lang="ts" setup>
import { toRef, watch } from 'vue';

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
  isFormHydrating,
  useFormHydration,
  useKettleOptions,
} from '../../composables';

interface FtpServerOption {
  host: string;
  id: string;
  label: string;
  port: number;
  username: string;
}

interface Props {
  formData?: Record<string, any>;
  ftpServerOptions?: FtpServerOption[];
}

const props = withDefaults(defineProps<Props>(), {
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

const { values: dateFormats } = useKettleOptions('conversion.date-formats');
const { options: existFileOptions } = useKettleOptions(
  'job-ftp.file-exists-actions',
);

const form = useFormHydration(
  {
    appendFilename: true,
    binaryMode: false,
    controlEncoding: '',
    dateFormat: '',
    existFile: '',
    includeDate: false,
    includeDateInExtension: false,
    includeTime: false,
    name: '',
    parallel: false,
    remoteDirectory: '',
    remoteTargetDirectory: '',
    remove: false,
    server: '',
    shellName: '',
    timeout: 0,
    wildcard: '',
  },
  toRef(props, 'formData'),
);

// When remove is enabled, disable move and clear remoteTargetDirectory
watch(
  () => form.remove,
  (val) => {
    if (isFormHydrating()) return;
    if (val) {
      form.remoteTargetDirectory = '';
    }
  },
);

function submitForm() {
  return { state: true, mxCellProperties: { ...form } };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="basic">
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称" required>
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>

          <ElFormItem label="已存在文件处理">
            <ElSelect
              v-model="form.existFile"
              class="w-full"
              clearable
              placeholder="请选择处理方式"
            >
              <ElOption
                v-for="opt in existFileOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </ElFormItem>

          <ElFormItem label="日期格式">
            <ElSelect
              v-model="form.dateFormat"
              :disabled="form.includeDate || form.includeTime"
              class="w-full"
              clearable
              placeholder="请选择日期格式"
            >
              <ElOption
                v-for="fmt in dateFormats"
                :key="fmt"
                :label="fmt"
                :value="fmt"
              />
            </ElSelect>
          </ElFormItem>
        </div>

        <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
          <ElCheckbox v-model="form.includeDate"> 包含日期 </ElCheckbox>
          <ElCheckbox v-model="form.includeTime"> 包含时间 </ElCheckbox>
          <ElCheckbox v-model="form.includeDateInExtension">
            日期包含在扩展名中
          </ElCheckbox>
          <ElCheckbox v-model="form.appendFilename"> 追加文件名 </ElCheckbox>
          <ElCheckbox v-model="form.binaryMode"> 二进制模式 </ElCheckbox>
          <ElCheckbox v-model="form.parallel"> 并行执行 </ElCheckbox>
        </div>
      </ElTabPane>

      <ElTabPane label="远程" name="remote">
        <div class="grid grid-cols-2 gap-x-4">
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

          <ElFormItem label="通配符">
            <ElInput v-model="form.wildcard" placeholder="请输入通配符" />
          </ElFormItem>

          <ElFormItem label="远程目录">
            <ElInput
              v-model="form.remoteDirectory"
              placeholder="请输入远程目录"
            />
          </ElFormItem>

          <ElFormItem label="超时时间(秒)">
            <ElInputNumber
              v-model="form.timeout"
              :min="0"
              class="w-full"
              controls-position="right"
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

          <ElFormItem label="远程目标目录">
            <ElInput
              v-model="form.remoteTargetDirectory"
              :disabled="form.remove"
              placeholder="请输入远程目标目录"
            />
          </ElFormItem>
        </div>

        <div class="mt-3">
          <ElCheckbox v-model="form.remove"> 删除远程目录 </ElCheckbox>
        </div>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
