<script lang="ts" setup>
/**
 * MongodbOutput — MongoDB 输出步骤
 *
 * 从 Vue 2 + Quasar 迁移至 Vue 3 + Composition API + TypeScript + Element Plus。
 * 功能：MongoDB 连接配置、数据库/集合选择、字段映射、索引管理、写入选项。
 */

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

// ─── 类型 ─────────────────────────────────────────────────────────────────────

interface FieldMappingRow {
  json: string;
  match: string;
  modifierMode: string;
  modifierPolicy: string;
  nullValue: string;
  source: string;
  target: string;
  useSourceField: string;
}

interface IndexRow {
  index: string;
  operation: string;
  sparse: string;
  unique: string;
}

interface Props {
  formData?: Record<string, any>;
  previousSteps?: StepNode[];
}

const props = defineProps<Props>();

const form = useFormHydration(
  {
    name: '',
    host: '',
    port: '',
    ssl: false,
    replica: false,
    authenticateDB: '',
    username: '',
    password: '',
    mechanism: '',
    kerberos: false,
    connectTimeout: '',
    socketTimeout: '',
    database: '',
    collection: '',
    batchInsertSize: '10000',
    truncate: false,
    update: false,
    upSert: false,
    multiUpdate: false,
    modifierUpdate: false,
    writeCorn: '',
    writeCornTimeout: '',
    journaled: false,
    readPreference: '',
    writeRetryTimes: '5',
    delay: '10',
    fieldMapping: [] as FieldMappingRow[],
    indices: [] as IndexRow[],
    parallel: 1,
    distribute: true,
  },
  toRef(props, 'formData'),
);

const { forbiddenParallel } = useParallelCheck(toRef(props, 'previousSteps'));
const { sourceFields } = useSourceFields(toRef(props, 'previousSteps'));

// ─── 选项常量 ─────────────────────────────────────────────────────────────────

const mechanismOptions = ['SCRAM-SHA-1', 'MONGODB-CR'];
const readPreferenceOptions = [
  'primary',
  'primaryPreferred',
  'secondary',
  'secondaryPreferred',
  'nearest',
];
const yesOrNo = ['Y', 'N'];
const nulValues = ['Insert NULL', 'Ignore'];
const modifierModes = ['N/A', '$set', '$inc', '$push'];
const modifierPolicies = ['Insert&Update', 'Insert', 'Update'];
const indexOperations = ['Create', 'Drop'];

// ─── 动态加载的数据 ───────────────────────────────────────────────────────────

const databaseNames = ref<string[]>([]);
const collectionNames = ref<string[]>([]);
const writeConcerns = ref<string[]>([]);

/** 构建 MongoDB 连接参数 */
function buildConnectionParams() {
  return {
    host: form.host,
    port: form.port,
    replica: form.replica,
    authenticateDB: form.authenticateDB,
    mechanism: form.mechanism,
    username: form.username,
    password: form.password,
    kerberos: form.kerberos,
    database: form.database,
  };
}

async function loadDBNames() {
  try {
    const params = buildConnectionParams();
    const result = await requestClient.post<string[]>('/mongodb/db-names', {
      payload: JSON.stringify(params),
    });
    databaseNames.value = result;
  } catch {
    // 加载失败保持原列表
  }
}

async function loadCollections() {
  try {
    const params = buildConnectionParams();
    const result = await requestClient.post<string[]>('/mongodb/collections', {
      payload: JSON.stringify(params),
    });
    collectionNames.value = result;
  } catch {
    // 加载失败保持原列表
  }
}

async function loadWriteConcerns() {
  try {
    const params = buildConnectionParams();
    const result = await requestClient.post<string[]>(
      '/mongodb/write-concerns',
      { payload: JSON.stringify(params) },
    );
    writeConcerns.value = result;
  } catch {
    // 加载失败保持原列表
  }
}

// ─── 字段映射表操作 ───────────────────────────────────────────────────────────

function createEmptyFieldMapping(): FieldMappingRow {
  return {
    source: '',
    target: '',
    useSourceField: '',
    nullValue: '',
    json: '',
    match: '',
    modifierMode: '',
    modifierPolicy: '',
  };
}

function addFieldMapping() {
  form.fieldMapping.push(createEmptyFieldMapping());
}

function appendDiffParameter() {
  const existingSources = new Set(
    form.fieldMapping.map((p) => p.source),
  );
  for (const field of sourceFields.value) {
    if (!existingSources.has(field)) {
      form.fieldMapping.push({
        ...createEmptyFieldMapping(),
        source: field,
      });
    }
  }
}

function addAllParameter() {
  for (const field of sourceFields.value) {
    form.fieldMapping.push({
      ...createEmptyFieldMapping(),
      source: field,
    });
  }
}

function clearAndAddParameter() {
  form.fieldMapping = [];
  addAllParameter();
}

function deleteFieldMapping(index: number) {
  form.fieldMapping.splice(index, 1);
}

// ─── 索引表操作 ───────────────────────────────────────────────────────────────

function addIndex() {
  form.indices.push({
    index: '',
    operation: '',
    unique: '',
    sparse: '',
  });
}

function deleteIndex(index: number) {
  form.indices.splice(index, 1);
}

// ─── 更新状态联动 ─────────────────────────────────────────────────────────────

function changeUpdateStatus() {
  if (!form.update) {
    form.upSert = false;
    form.modifierUpdate = false;
  }
  if (!form.modifierUpdate) {
    form.multiUpdate = false;
    form.readPreference = '';
  }
}

// ─── 表单提交 ────────────────────────────────────────────────────────────────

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
      <!-- 基础信息：连接配置 -->
      <ElTabPane label="基础配置" name="basic">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="步骤名称" required>
            <ElInput v-model="form.name" placeholder="请输入步骤名称" />
          </ElFormItem>
          <ElFormItem label="主机">
            <ElInput v-model="form.host" placeholder="请输入主机地址" />
          </ElFormItem>
          <ElFormItem label="端口">
            <ElInput v-model="form.port" placeholder="请输入端口" />
          </ElFormItem>
          <ElFormItem label="认证数据库">
            <ElInput
              v-model="form.authenticateDB"
              placeholder="请输入认证数据库"
            />
          </ElFormItem>
          <ElFormItem label="用户名">
            <ElInput v-model="form.username" placeholder="请输入用户名" />
          </ElFormItem>
          <ElFormItem label="密码">
            <ElInput
              v-model="form.password"
              placeholder="请输入密码"
              show-password
              type="password"
            />
          </ElFormItem>
          <ElFormItem label="认证机制">
            <ElSelect
              v-model="form.mechanism"
              class="w-full"
              clearable
              placeholder="选择认证机制"
            >
              <ElOption
                v-for="m in mechanismOptions"
                :key="m"
                :label="m"
                :value="m"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="连接超时(ms)">
            <ElInput
              v-model="form.connectTimeout"
              placeholder="连接超时"
            />
          </ElFormItem>
          <ElFormItem label="Socket 超时(ms)">
            <ElInput
              v-model="form.socketTimeout"
              placeholder="Socket 超时"
            />
          </ElFormItem>
          <ElFormItem label="连接配置">
            <ElCheckbox v-model="form.ssl">SSL</ElCheckbox>
            <ElCheckbox v-model="form.replica">副本集</ElCheckbox>
            <ElCheckbox v-model="form.kerberos">使用 Kerberos</ElCheckbox>
          </ElFormItem>
        </div>
      </ElTabPane>

      <!-- 选项：数据库/集合/写入配置 -->
      <ElTabPane label="选项" name="option">
        <div class="grid grid-cols-2 gap-x-4">
          <ElFormItem label="数据库">
            <div class="flex w-full items-center gap-2">
              <ElSelect
                v-model="form.database"
                class="flex-1"
                clearable
                filterable
                placeholder="选择数据库"
              >
                <ElOption
                  v-for="db in databaseNames"
                  :key="db"
                  :label="db"
                  :value="db"
                />
              </ElSelect>
              <ElButton @click="loadDBNames">刷新</ElButton>
            </div>
          </ElFormItem>
          <ElFormItem label="集合">
            <div class="flex w-full items-center gap-2">
              <ElSelect
                v-model="form.collection"
                class="flex-1"
                clearable
                filterable
                placeholder="选择集合"
              >
                <ElOption
                  v-for="col in collectionNames"
                  :key="col"
                  :label="col"
                  :value="col"
                />
              </ElSelect>
              <ElButton @click="loadCollections">
                刷新
              </ElButton>
            </div>
          </ElFormItem>
          <ElFormItem label="批量插入大小">
            <ElInput
              v-model="form.batchInsertSize"
              placeholder="批量插入大小"
            />
          </ElFormItem>
          <ElFormItem label="写入关注">
            <div class="flex w-full items-center gap-2">
              <ElSelect
                v-model="form.writeCorn"
                class="flex-1"
                clearable
                filterable
                placeholder="选择写入关注"
              >
                <ElOption
                  v-for="wc in writeConcerns"
                  :key="wc"
                  :label="wc"
                  :value="wc"
                />
              </ElSelect>
              <ElButton @click="loadWriteConcerns">
                刷新
              </ElButton>
            </div>
          </ElFormItem>
          <ElFormItem label="写入超时">
            <ElInput
              v-model="form.writeCornTimeout"
              placeholder="写入超时"
            />
          </ElFormItem>
          <ElFormItem label="读取偏好">
            <ElSelect
              v-model="form.readPreference"
              :disabled="!form.modifierUpdate"
              class="w-full"
              clearable
              placeholder="选择读取偏好"
            >
              <ElOption
                v-for="rp in readPreferenceOptions"
                :key="rp"
                :label="rp"
                :value="rp"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="重试次数">
            <ElInput
              v-model="form.writeRetryTimes"
              placeholder="重试次数"
            />
          </ElFormItem>
          <ElFormItem label="重试间隔(ms)">
            <ElInput
              v-model="form.delay"
              placeholder="重试间隔"
            />
          </ElFormItem>
          <div class="col-span-2 flex flex-wrap gap-x-1">
            <ElCheckbox v-model="form.truncate">清空集合</ElCheckbox>
            <ElCheckbox v-model="form.update" @change="changeUpdateStatus">
              更新
            </ElCheckbox>
            <ElCheckbox
              v-model="form.upSert"
              :disabled="!form.update"
            >
              Upsert
            </ElCheckbox>
            <ElCheckbox
              v-model="form.modifierUpdate"
              :disabled="!form.update"
              @change="changeUpdateStatus"
            >
              修饰符更新
            </ElCheckbox>
            <ElCheckbox
              v-model="form.multiUpdate"
              :disabled="!form.modifierUpdate"
            >
              多文档更新
            </ElCheckbox>
            <ElCheckbox v-model="form.journaled">日志模式</ElCheckbox>
          </div>
        </div>
      </ElTabPane>

      <!-- 字段映射 -->
      <ElTabPane label="输出字段" name="field">
        <div class="mb-2 flex justify-end">
          <ElDropdown
            split-button
            type="primary"
            size="small"
            @click="addFieldMapping"
          >
            添加
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem @click="appendDiffParameter">
                  追加差异
                </ElDropdownItem>
                <ElDropdownItem @click="addAllParameter">
                  添加全部
                </ElDropdownItem>
                <ElDropdownItem @click="clearAndAddParameter">
                  清除并添加
                </ElDropdownItem>
              </ElDropdownMenu>
            </template>
          </ElDropdown>
        </div>
        <ElTable :data="form.fieldMapping" border max-height="500" stripe>
          <ElTableColumn fixed label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteFieldMapping($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn fixed label="源字段" min-width="130">
            <template #default="{ row }">
              <ElSelect
                v-model="row.source"
                allow-create
                class="w-full"
                filterable
                placeholder="选择字段"
                size="small"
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
          <ElTableColumn label="目标字段" min-width="130">
            <template #default="{ row }">
              <ElInput
                v-model="row.target"
                placeholder="目标字段"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="使用字段名" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.useSourceField"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="v in yesOrNo"
                  :key="v"
                  :label="v"
                  :value="v"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="空值处理" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.nullValue"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="v in nulValues"
                  :key="v"
                  :label="v"
                  :value="v"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="JSON" width="90">
            <template #default="{ row }">
              <ElSelect
                v-model="row.json"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="v in yesOrNo"
                  :key="v"
                  :label="v"
                  :value="v"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="匹配" width="90">
            <template #default="{ row }">
              <ElSelect
                v-model="row.match"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="v in yesOrNo"
                  :key="v"
                  :label="v"
                  :value="v"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="修改操作" min-width="110">
            <template #default="{ row }">
              <ElSelect
                v-model="row.modifierMode"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="m in modifierModes"
                  :key="m"
                  :label="m"
                  :value="m"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="修改策略" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.modifierPolicy"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="p in modifierPolicies"
                  :key="p"
                  :label="p"
                  :value="p"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElTabPane>

      <!-- 索引 -->
      <ElTabPane label="索引" name="index">
        <div class="mb-2 flex justify-end">
          <ElButton size="small" type="primary" @click="addIndex">
            添加
          </ElButton>
        </div>
        <ElTable :data="form.indices" border max-height="400" stripe>
          <ElTableColumn label="操作" width="70">
            <template #default="{ $index }">
              <ElButton
                link
                size="small"
                type="danger"
                @click="deleteIndex($index)"
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
          <ElTableColumn label="索引字段" min-width="150">
            <template #default="{ row }">
              <ElInput
                v-model="row.index"
                placeholder="索引字段"
                size="small"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作类型" min-width="120">
            <template #default="{ row }">
              <ElSelect
                v-model="row.operation"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="op in indexOperations"
                  :key="op"
                  :label="op"
                  :value="op"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="唯一" width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.unique"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="v in yesOrNo"
                  :key="v"
                  :label="v"
                  :value="v"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
          <ElTableColumn label="稀疏" width="100">
            <template #default="{ row }">
              <ElSelect
                v-model="row.sparse"
                class="w-full"
                clearable
                placeholder="选择"
                size="small"
              >
                <ElOption
                  v-for="v in yesOrNo"
                  :key="v"
                  :label="v"
                  :value="v"
                />
              </ElSelect>
            </template>
          </ElTableColumn>
        </ElTable>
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
