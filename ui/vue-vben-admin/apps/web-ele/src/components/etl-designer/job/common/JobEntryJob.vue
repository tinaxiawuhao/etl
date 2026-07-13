<script lang="ts" setup>
import { ref, toRef } from 'vue';
import type { StepNode } from '../../types';

import {
  ElButton,
  ElCheckbox,
  ElFormItem,
  ElInput,
  ElMessage,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import { useFormHydration, useSourceFields } from '../../composables';
import ShellSelectDialog from '../../base/ShellSelectDialog.vue';

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
  shellContext?: { parentId?: number; projectId?: number };
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    shellId: null as null | number,
    shellName: '',
    executeEachRow: false,
    passingExport: false,
    expandRemoteOnSlave: false,
    waitRemoteFinished: true,
    followingAbortRemotely: false,
    paramsFromPrevious: false,
    resultArguments: [] as { argument: null | string }[],
    argFromPrevious: false,
    passingAllParameters: true,
    nameArguments: [] as { field: null | string; name: null | string; value: null | string }[],
    parallel: false,
  },
  toRef(props, 'formData'),
);
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const shellDialogVisible = ref(false);

function selectShell(shell: { id: number; label: string; name?: string }) {
  form.shellId = shell.id;
  form.shellName = shell.name ?? shell.label;
}

// ── 参数表格操作 ────────────────────────────────────────────────────────────

function addResultArguments() {
  form.resultArguments.push({ argument: null });
}

function deleteResultArguments(index: number) {
  form.resultArguments.splice(index, 1);
}

function addNameArguments() {
  form.nameArguments.push({ name: null, field: null, value: null });
}

function deleteNameArguments(index: number) {
  form.nameArguments.splice(index, 1);
}

// ── 提交 ────────────────────────────────────────────────────────────────────

function validateForm(): boolean {
  if (!form.name?.trim()) {
    ElMessage.warning('请填写步骤名称');
    return false;
  }
  if (!form.shellId) {
    ElMessage.warning('请选择作业');
    return false;
  }
  return true;
}

function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm, validateForm });
</script>

<template>
  <div class="w-full">
    <ElTabs model-value="basic">
      <!-- ── 基础标签页 ─────────────────────────────────────────────── -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="作业">
            <ElInput
              v-model="form.shellName"
              placeholder="请选择作业"
              readonly
            >
              <template #append>
                <ElButton size="small" @click="shellDialogVisible = true">
                  <template #default><span class="text-xs">...</span></template>
                </ElButton>
              </template>
            </ElInput>
          </ElFormItem>
          <div class="col-span-full my-3 flex flex-wrap gap-x-4 gap-y-2">
            <ElCheckbox v-model="form.executeEachRow">
              对每个输入行执行
            </ElCheckbox>
            <ElCheckbox v-model="form.passingExport">
              传递导出
            </ElCheckbox>
            <ElCheckbox v-model="form.expandRemoteOnSlave">
              扩展远程作业
            </ElCheckbox>
            <ElCheckbox v-model="form.waitRemoteFinished">
              等待远程完成
            </ElCheckbox>
            <ElCheckbox v-model="form.followingAbortRemotely">
              跟随远程中止
            </ElCheckbox>
            <ElCheckbox v-model="form.parallel">并行执行</ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- ── 参数标签页 ─────────────────────────────────────────────── -->
      <ElTabPane label="参数" name="argument">
        <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
          <ElCheckbox v-model="form.paramsFromPrevious">
            复制上一步结果作为参数
          </ElCheckbox>
        </div>
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addResultArguments">
            新增
          </ElButton>
        </div>
        <ElTable :data="form.resultArguments" border style="width: 100%">
          <ElTableColumn label="操作" width="80">
            <template #default="{ $index }">
              <ElButton
                circle
                size="small"
                type="danger"
                @click="deleteResultArguments($index)"
              >
                <template #default><span class="text-xs">x</span></template>
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="字段">
            <template #default="{ row }">
              <ElSelect
                v-model="row.argument"
                allow-create
                class="w-full"
                filterable
                placeholder="选择上一步结果字段"
              >
                <ElOption
                  v-for="field in sourceFields"
                  :key="field"
                  :label="field"
                  :value="field"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- ── 命名参数标签页 ─────────────────────────────────────────── -->
      <ElTabPane label="命名参数" name="names">
        <div class="my-3 flex flex-wrap gap-x-4 gap-y-2">
          <ElCheckbox v-model="form.argFromPrevious">
            复制上一步结果作为参数
          </ElCheckbox>
          <ElCheckbox v-model="form.passingAllParameters">
            传递参数到子作业
          </ElCheckbox>
        </div>
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addNameArguments">
            新增
          </ElButton>
        </div>
        <ElTable :data="form.nameArguments" border style="width: 100%">
          <ElTableColumn label="操作" width="80">
            <template #default="{ $index }">
              <ElButton
                circle
                size="small"
                type="danger"
                @click="deleteNameArguments($index)"
              >
                <template #default><span class="text-xs">x</span></template>
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="参数">
            <template #default="{ row }">
              <ElInput v-model="row.name" placeholder="参数名" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="来源字段">
            <template #default="{ row }">
              <ElSelect
                v-model="row.field"
                allow-create
                class="w-full"
                filterable
                placeholder="选择来源字段"
              >
                <ElOption
                  v-for="field in sourceFields"
                  :key="field"
                  :label="field"
                  :value="field"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="值">
            <template #default="{ row }">
              <ElInput v-model="row.value" placeholder="值" />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>
    </ElTabs>

    <ShellSelectDialog
      v-model="shellDialogVisible"
      category="1"
      empty-text="暂无可用作业"
      :parent-id="props.shellContext?.parentId"
      :project-id="props.shellContext?.projectId"
      title="选择作业"
      @select="selectShell"
    />
  </div>
</template>
