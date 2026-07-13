<script lang="ts" setup>
import type { Application, Privilege, Resource } from '#/api/basic';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  ElButton,
  ElDatePicker,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  auditApplicationsApi,
  deleteApplyApi,
  fetchPrivilegesByResourceApi,
  pageApplicationsApi,
  searchResourcesApi,
  submitApplicationApi,
} from '#/api/basic';
import { formatDateOnly } from '#/utils/date';

const activeTab = ref('apply');

// ─── 申请 Tab ──────────────────────────────────────────────────────────────────
const applyLoading = ref(false);
const applyRows = ref<Application[]>([]);
const applyTotal = ref(0);
const applyQuery = reactive({ pageNo: 1, pageSize: 10 });

async function loadApplyRows() {
  applyLoading.value = true;
  try {
    const result = await pageApplicationsApi({
      pageNo: applyQuery.pageNo,
      pageSize: applyQuery.pageSize,
      searchAudit: false,
    });
    applyRows.value = result.items;
    applyTotal.value = result.total;
  } finally {
    applyLoading.value = false;
  }
}

async function deleteApplication(row: Application) {
  await ElMessageBox.confirm('确认删除该申请？', '删除确认', {
    type: 'warning',
  });
  await deleteApplyApi(row.id);
  ElMessage.success('删除成功');
  await loadApplyRows();
}

// ─── 审核 Tab ──────────────────────────────────────────────────────────────────
const auditLoading = ref(false);
const auditRows = ref<Application[]>([]);
const auditTotal = ref(0);
const auditQuery = reactive({
  creator: '',
  pageNo: 1,
  pageSize: 10,
});
const selectedAuditRows = ref<Application[]>([]);

function handleAuditSelectionChange(selection: Application[]) {
  selectedAuditRows.value = selection;
}

async function loadAuditRows() {
  auditLoading.value = true;
  try {
    const result = await pageApplicationsApi({
      creator: auditQuery.creator || undefined,
      pageNo: auditQuery.pageNo,
      pageSize: auditQuery.pageSize,
      searchAudit: true,
    });
    auditRows.value = result.items;
    auditTotal.value = result.total;
  } finally {
    auditLoading.value = false;
  }
}

async function auditApplications(status: string, label: string) {
  if (selectedAuditRows.value.length === 0) return;
  await ElMessageBox.confirm(`确认${label}选中的申请？`, '审核确认', {
    type: 'warning',
  });
  await auditApplicationsApi({
    applyIdList: selectedAuditRows.value.map((item) => item.id),
    auditStatus: status,
  });
  ElMessage.success(`${label}成功`);
  await loadAuditRows();
}

// ─── 申请对话框 ────────────────────────────────────────────────────────────────
const dialogVisible = ref(false);
const resourceOptions = ref<Resource[]>([]);
const resourceSearchLoading = ref(false);
const privilegeOptions = ref<Privilege[]>([]);
const selectedResourceId = ref<number>();

const form = reactive({
  expireDate: '',
  privilegeId: undefined as number | undefined,
  reason: '',
});

function resetForm() {
  Object.assign(form, {
    expireDate: '',
    privilegeId: undefined,
    reason: '',
  });
  selectedResourceId.value = undefined;
  resourceOptions.value = [];
  privilegeOptions.value = [];
}

function openDialog() {
  resetForm();
  dialogVisible.value = true;
}

async function searchResources(val: string) {
  resourceSearchLoading.value = true;
  try {
    resourceOptions.value = await searchResourcesApi(val);
  } finally {
    resourceSearchLoading.value = false;
  }
}

async function onResourceChange(resourceId: number) {
  form.privilegeId = undefined;
  privilegeOptions.value = [];
  if (resourceId) {
    privilegeOptions.value = await fetchPrivilegesByResourceApi(resourceId);
  }
}

async function onResourceClear() {
  selectedResourceId.value = undefined;
  privilegeOptions.value = [];
  form.privilegeId = undefined;
}

async function submitForm() {
  if (!form.privilegeId) {
    ElMessage.warning('请选择权限类型');
    return;
  }
  if (!form.expireDate) {
    ElMessage.warning('请选择到期日期');
    return;
  }
  if (!form.reason) {
    ElMessage.warning('请输入申请原因');
    return;
  }
  await submitApplicationApi({
    expireDate: form.expireDate,
    privilegeId: form.privilegeId,
    reason: form.reason,
  });
  ElMessage.success('申请成功');
  dialogVisible.value = false;
  await loadApplyRows();
}

// ─── 初始化 ────────────────────────────────────────────────────────────────────
onMounted(async () => {
  await Promise.all([loadApplyRows(), loadAuditRows()]);
});
</script>

<template>
  <Page title="权限申请">
    <ElTabs v-model="activeTab">
      <!-- ────── 申请 Tab ────── -->
      <ElTabPane label="申请" name="apply">
        <div class="mb-4 flex justify-end">
          <ElButton type="primary" @click="openDialog">
            <IconifyIcon class="mr-1" icon="lucide:file-plus" />
            新建申请
          </ElButton>
        </div>
        <ElTable :data="applyRows" border stripe v-loading="applyLoading">
          <ElTableColumn
            label="资源名称"
            min-width="160"
            prop="privilegeName"
          />
          <ElTableColumn
            label="权限类型"
            min-width="120"
            prop="privilegeCategory"
          />
          <ElTableColumn
            label="申请原因"
            min-width="200"
            prop="reason"
            show-overflow-tooltip
          />
          <ElTableColumn label="到期时间" min-width="160">
            <template #default="{ row }">
              {{ formatDateOnly(row.expireDate) }}
            </template>
          </ElTableColumn>
          <ElTableColumn fixed="right" label="操作" width="100">
            <template #default="{ row }">
              <ElButton link type="danger" @click="deleteApplication(row)">
                删除
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
        <div class="mt-4 flex justify-end">
          <ElPagination
            v-model:current-page="applyQuery.pageNo"
            v-model:page-size="applyQuery.pageSize"
            :page-sizes="[10, 50, 100]"
            :total="applyTotal"
            layout="total, sizes, prev, pager, next"
            @current-change="loadApplyRows"
            @size-change="loadApplyRows"
          />
        </div>
      </ElTabPane>

      <!-- ────── 审核 Tab ────── -->
      <ElTabPane label="审核" name="audit">
        <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div class="flex flex-wrap gap-3">
            <ElInput
              v-model="auditQuery.creator"
              class="w-72"
              clearable
              placeholder="搜索申请人"
              @clear="loadAuditRows"
              @keyup.enter="loadAuditRows"
            >
              <template #prefix>
                <IconifyIcon icon="lucide:search" />
              </template>
            </ElInput>
          </div>
          <div class="flex gap-2">
            <ElButton
              v-if="selectedAuditRows.length > 0"
              type="primary"
              @click="auditApplications('1', '通过')"
            >
              <IconifyIcon class="mr-1" icon="lucide:check-circle" />
              通过 ({{ selectedAuditRows.length }})
            </ElButton>
            <ElButton
              v-if="selectedAuditRows.length > 0"
              type="warning"
              @click="auditApplications('9', '驳回')"
            >
              <IconifyIcon class="mr-1" icon="lucide:x-circle" />
              驳回 ({{ selectedAuditRows.length }})
            </ElButton>
          </div>
        </div>
        <ElTable
          :data="auditRows"
          border
          stripe
          v-loading="auditLoading"
          @selection-change="handleAuditSelectionChange"
        >
          <ElTableColumn type="selection" width="50" />
          <ElTableColumn
            label="资源名称"
            min-width="160"
            prop="privilegeName"
          />
          <ElTableColumn
            label="权限类型"
            min-width="120"
            prop="privilegeCategory"
          />
          <ElTableColumn
            label="申请原因"
            min-width="200"
            prop="reason"
            show-overflow-tooltip
          />
          <ElTableColumn label="到期时间" min-width="160">
            <template #default="{ row }">
              {{ formatDateOnly(row.expireDate) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="申请人" min-width="100" prop="creator" />
        </ElTable>
        <div class="mt-4 flex justify-end">
          <ElPagination
            v-model:current-page="auditQuery.pageNo"
            v-model:page-size="auditQuery.pageSize"
            :page-sizes="[10, 50, 100]"
            :total="auditTotal"
            layout="total, sizes, prev, pager, next"
            @current-change="loadAuditRows"
            @size-change="loadAuditRows"
          />
        </div>
      </ElTabPane>
    </ElTabs>

    <!-- ────── 新建申请对话框 ────── -->
    <ElDialog v-model="dialogVisible" title="权限申请" width="500px">
      <ElForm :model="form" label-width="90px">
        <ElFormItem label="资源" required>
          <ElSelect
            v-model="selectedResourceId"
            :loading="resourceSearchLoading"
            :remote-method="searchResources"
            class="w-full"
            clearable
            filterable
            placeholder="搜索并选择资源"
            remote
            @change="onResourceChange"
            @clear="onResourceClear"
          >
            <ElOption
              v-for="res in resourceOptions"
              :key="res.id"
              :label="`${res.name} (${res.category || ''})`"
              :value="res.id!"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="权限类型" required>
          <ElSelect
            v-model="form.privilegeId"
            class="w-full"
            clearable
            placeholder="请先选择资源"
          >
            <ElOption
              v-for="priv in privilegeOptions"
              :key="priv.id"
              :label="priv.category"
              :value="priv.id"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="到期日期" required>
          <ElDatePicker
            v-model="form.expireDate"
            class="!w-full"
            placeholder="选择到期日期"
            type="date"
            value-format="YYYY-MM-DD"
          />
        </ElFormItem>
        <ElFormItem label="申请原因" required>
          <ElInput
            v-model="form.reason"
            :rows="3"
            placeholder="请输入申请原因"
            type="textarea"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="dialogVisible = false">取消</ElButton>
        <ElButton type="primary" @click="submitForm">提交申请</ElButton>
      </template>
    </ElDialog>
  </Page>
</template>
