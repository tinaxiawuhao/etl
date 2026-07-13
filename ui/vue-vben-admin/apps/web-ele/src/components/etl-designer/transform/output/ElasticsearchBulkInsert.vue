<script lang="ts" setup>
import type { StepNode } from '../../types';

import { ref, toRef } from 'vue';

import {
  ElButton,
  ElCheckbox,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

import {
  useFormHydration,
  useParallelCheck,
  useSourceFields,
} from '../../composables';
import { requestClient } from '#/api/request';

interface ServerRow {
  address: string | null;
  port: string | null;
}

interface SettingRow {
  setting: string | null;
  value: string | null;
}

interface MappingRow {
  field: string | null;
  target: string | null;
}

interface Props {
  formData?: Record<string, any>;
  nextSteps?: StepNode[];
  previousSteps?: StepNode[];
  shellContext?: any;
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    index: '',
    type: '',
    idField: '' as string,
    batchSize: 50000,
    time: undefined as number | undefined,
    timeUnit: 'SECONDS',
    stopOnError: true,
    overwriteIfExist: false,
    outputRows: false,
    fromJson: false,
    outputId: '',
    jsonField: '',
    servers: [] as ServerRow[],
    mappings: [] as MappingRow[],
    settings: [] as SettingRow[],
    parallel: 1,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

const testResult = ref<string>('');

const timeUnits = [
  'NANOSECONDS',
  'MICROSECONDS',
  'MILLISECONDS',
  'SECONDS',
  'MINUTES',
  'HOURS',
  'DAYS',
];

// --- Utility ---
function toHump(value: string): string {
  return value.toLowerCase().replace(/_(\w)/g, (_match: string, p1: string) =>
    p1.toUpperCase(),
  );
}

// --- Server CRUD ---
function addServer() {
  form.servers.push({ address: null, port: null });
}

function deleteServer(index: number) {
  form.servers.splice(index, 1);
}

// --- Setting CRUD ---
function addSetting() {
  form.settings.push({ setting: null, value: null });
}

function deleteSetting(index: number) {
  form.settings.splice(index, 1);
}

// --- Mapping CRUD ---
function addMapping() {
  form.mappings.push({ field: null, target: null });
}

function appendDiffMapping() {
  const existing = new Set(form.mappings.map((m) => m.field));
  for (const field of sourceFields.value) {
    if (!existing.has(field)) {
      form.mappings.push({ field, target: null });
    }
  }
}

function addAllMapping() {
  for (const field of sourceFields.value) {
    form.mappings.push({ field, target: null });
  }
}

function clearAndAddMapping() {
  form.mappings = [];
  addAllMapping();
}

function deleteMapping(index: number) {
  form.mappings.splice(index, 1);
}

function onMappingFieldChange(row: MappingRow, val: string) {
  row.target = toHump(val);
}

// --- Test connection ---
async function testConnection() {
  try {
    const result = await requestClient.post<{ name: string; numNodes: number }>(
      '/elasticsearch/test',
      {
        payload: JSON.stringify({
          servers: form.servers,
          settings: form.settings,
        }),
      },
    );
    testResult.value = `连接成功: ${result.name}, 节点数: ${result.numNodes}`;
    ElMessage.success(testResult.value);
  } catch {
    testResult.value = '连接失败';
    ElMessage.error('Elasticsearch连接失败');
  }
}

// --- Submit ---
function submitForm() {
  return {
    state: true,
    mxCellProperties: { ...form },
  };
}

defineExpose({ submitForm });
</script>

<template>
  <div>
    <ElTabs model-value="basic">
      <!-- Basic tab -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="名称">
            <ElInput v-model="form.name" placeholder="请输入名称" />
          </ElFormItem>

          <ElFormItem label="索引">
            <ElInput v-model="form.index" placeholder="索引名称" />
          </ElFormItem>

          <ElFormItem label="类型">
            <ElInput v-model="form.type" placeholder="类型" />
          </ElFormItem>

          <ElFormItem label="批量大小">
            <ElInputNumber
              v-model="form.batchSize"
              :min="1"
              class="w-full"
              placeholder="批量大小"
            />
          </ElFormItem>

          <ElFormItem label="ID字段">
            <ElSelect
              v-model="form.idField"
              class="w-full"
              clearable
              filterable
              placeholder="选择ID字段"
            >
              <ElOption
                v-for="f in sourceFields"
                :key="f"
                :label="f"
                :value="f"
              />
            </ElSelect>
          </ElFormItem>

          <div class="grid grid-cols-2 gap-4">
            <ElFormItem label="超时时间">
              <ElInputNumber
                v-model="form.time"
                class="w-full"
                placeholder="超时"
              />
            </ElFormItem>

            <ElFormItem label="时间单位">
              <ElSelect v-model="form.timeUnit" class="w-full" clearable>
                <ElOption
                  v-for="u in timeUnits"
                  :key="u"
                  :label="u"
                  :value="u"
                />
              </ElSelect>
            </ElFormItem>
          </div>

          <div class="col-span-full flex flex-wrap gap-6">
            <ElCheckbox v-model="form.fromJson">JSON输入</ElCheckbox>
            <ElCheckbox v-model="form.outputRows">输出行</ElCheckbox>
            <ElCheckbox v-model="form.stopOnError">出错时停止</ElCheckbox>
            <ElCheckbox v-model="form.overwriteIfExist">覆盖已有</ElCheckbox>
          </div>

          <ElFormItem v-if="form.fromJson" label="JSON字段">
            <ElInput v-model="form.jsonField" placeholder="JSON字段名" />
          </ElFormItem>

          <ElFormItem v-if="form.outputRows" label="ID输出字段">
            <ElInput v-model="form.outputId" placeholder="ID输出字段名" />
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- Server config tab -->
      <ElTabPane label="连接信息" name="server">
        <div class="grid grid-cols-2 gap-x-4">
          <div>
            <!-- Server table -->
            <div class="mb-2 flex items-center justify-between">
              <span class="text-sm font-medium">服务器配置</span>
              <ElButton size="small" type="primary" @click="addServer">
                添加
              </ElButton>
            </div>

            <ElTable :data="form.servers" border class="mb-6" max-height="300" stripe>
              <ElTableColumn label="操作" width="60">
                <template #default="{ $index }">
                  <ElButton
                    link
                    size="small"
                    type="danger"
                    @click="deleteServer($index)"
                  >
                    删除
                  </ElButton>
                </template>
              </ElTableColumn>

              <ElTableColumn label="地址" min-width="120">
                <template #default="{ row }">
                  <ElInput v-model="row.address" placeholder="服务器地址" size="small" />
                </template>
              </ElTableColumn>

              <ElTableColumn label="端口" min-width="80">
                <template #default="{ row }">
                  <ElInput v-model="row.port" placeholder="端口" size="small" />
                </template>
              </ElTableColumn>
            </ElTable>
          </div>
          <div>
            <!-- Settings table -->
            <div class="mb-2 flex items-center justify-between">
              <span class="text-sm font-medium">连接配置</span>
              <ElButton size="small" type="primary" @click="addSetting">
                添加
              </ElButton>
            </div>

            <ElTable :data="form.settings" border class="mb-4" max-height="300" stripe>
              <ElTableColumn label="操作" width="60">
                <template #default="{ $index }">
                  <ElButton
                    link
                    size="small"
                    type="danger"
                    @click="deleteSetting($index)"
                  >
                    删除
                  </ElButton>
                </template>
              </ElTableColumn>

              <ElTableColumn label="设置项" min-width="120">
                <template #default="{ row }">
                  <ElInput v-model="row.setting" placeholder="设置项" size="small" />
                </template>
              </ElTableColumn>

              <ElTableColumn label="值" min-width="80">
                <template #default="{ row }">
                  <ElInput v-model="row.value" placeholder="值" size="small" />
                </template>
              </ElTableColumn>
            </ElTable>
          </div>
        </div>
        <div class="flex justify-start">
          <ElButton type="success" size="small" @click="testConnection">测试连接</ElButton>
        </div>
      </ElTabPane>

      <!-- Field mapping tab -->
      <ElTabPane label="输出字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElDropdown
            split-button
            type="primary"
            size="small"
            @click="addMapping"
          >
            添加
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem @click="appendDiffMapping">
                  追加差异
                </ElDropdownItem>
                <ElDropdownItem @click="addAllMapping">
                  添加全部
                </ElDropdownItem>
                <ElDropdownItem @click="clearAndAddMapping">
                  清除并添加
                </ElDropdownItem>
              </ElDropdownMenu>
            </template>
          </ElDropdown>
        </div>

        <ElTable :data="form.mappings" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteMapping($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>

          <ElTableColumn label="源字段" min-width="140">
            <template #default="{ row }">
              <ElSelect
                v-model="row.field"
                allow-create
                class="w-full"
                filterable
                placeholder="选择源字段"
                size="small"
                @update:model-value="(v: string) => onMappingFieldChange(row, v)"
              >
                <ElOption
                  v-for="f in sourceFields"
                  :key="f"
                  :label="f"
                  :value="f"
                />
              </ElSelect>
            </template>
          </ElTableColumn>

          <ElTableColumn label="目标字段" min-width="140">
            <template #default="{ row }">
              <ElInput
                v-model="row.target"
                placeholder="目标字段名"
                size="small"
              />
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- Running config tab -->
      <ElTabPane label="运行参数" name="runningConfig">
        <ElFormItem label="并行数">
          <ElInputNumber
            v-model="form.parallel"
            :disabled="forbiddenParallel"
            :min="1"
            :max="100"
          />
        </ElFormItem>
      </ElTabPane>
    </ElTabs>
  </div>
</template>
