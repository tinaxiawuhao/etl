<script lang="ts" setup>
import { onMounted, ref, toRef } from 'vue';

import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import { useFormHydration, useKettleOptions } from '../../composables';

interface Props {
  formData?: Record<string, any>;
}

const props = defineProps<Props>();

const { options: scopeOptions } = useKettleOptions('job-set-variable.scopes');

const form = useFormHydration(
  {
    mode: '',
    name: '',
    parallel: false,
    replaceVars: true,
  },
  toRef(props, 'formData'),
);

/**
 * Parameters table data stored separately as ref for ElTable compatibility.
 * Hydrated from formData.parameters in onMounted.
 */
const parameters = ref<Record<string, any>[]>([]);

onMounted(() => {
  if (props.formData?.parameters) {
    parameters.value = [...props.formData.parameters];
  }
});

function addParameter() {
  parameters.value.push({
    defaultValue: '',
    field: '',
    name: '',
    scope: '',
    value: '',
    variable: '',
  });
}

function deleteParameter(rowIndex: number) {
  parameters.value.splice(rowIndex, 1);
}

function submitForm() {
  return {
    mxCellProperties: {
      ...form,
      parameters: [...parameters.value],
    },
    state: true,
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div class="w-full">
    <div class="grid grid-cols-2 gap-x-4">
      <ElFormItem label="名称" required>
        <ElInput v-model="form.name" placeholder="请输入名称" />
      </ElFormItem>

      <ElFormItem label="变量作用域">
        <ElSelect v-model="form.mode" class="w-full" placeholder="请选择作用域">
          <ElOption
            v-for="opt in scopeOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </ElSelect>
      </ElFormItem>
    </div>

    <!-- ── 参数表 ── -->
    <div class="mt-2">
      <div class="mb-2 flex items-center justify-between">
        <span class="text-sm font-medium">参数列表</span>
        <ElButton size="small" type="primary" @click="addParameter">
          <IconifyIcon class="mr-1" icon="lucide:plus" />
          添加
        </ElButton>
      </div>

      <ElTable :data="parameters" border class="w-full" max-height="400">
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

        <ElTableColumn label="名称" min-width="120">
          <template #default="{ row }">
            <ElInput v-model="row.name" size="small" />
          </template>
        </ElTableColumn>

        <ElTableColumn label="值" min-width="120">
          <template #default="{ row }">
            <ElInput v-model="row.value" size="small" />
          </template>
        </ElTableColumn>

        <ElTableColumn label="作用域" min-width="180">
          <template #default="{ row }">
            <ElSelect v-model="row.scope" class="w-full" size="small">
              <ElOption
                v-for="opt in scopeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </ElSelect>
          </template>
        </ElTableColumn>
      </ElTable>
    </div>

    <!-- ── 复选框 ── -->
    <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
      <ElCheckbox v-model="form.replaceVars"> 替换变量 </ElCheckbox>
      <ElCheckbox v-model="form.parallel"> 并行执行 </ElCheckbox>
    </div>
  </div>
</template>
