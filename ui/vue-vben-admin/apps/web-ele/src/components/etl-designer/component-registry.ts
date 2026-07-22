/**
 * ETL Designer — 步骤组件注册表
 *
 * 将步骤类型字符串映射到 Vue 组件的懒加载工厂函数。
 * 使用 defineAsyncComponent + dynamic import 实现按需加载，
 * 避免一次性引入全部 75 个步骤组件导致包体积膨胀。
 *
 * 用法：
 *   import { resolveStepComponent, stepRegistry } from './component-registry';
 *   const StepComp = resolveStepComponent('TableInputMeta');
 *   // or
 *   const factory = stepRegistry['TableInputMeta'];
 *   const StepComp = defineAsyncComponent(factory);
 */
import { defineAsyncComponent, type Component } from 'vue';

// ─── 类型定义 ─────────────────────────────────────────────────────────────────

/** 步骤组件的懒加载工厂函数 */
type StepComponentLoader = () => Promise<{ default: Component }>;

/** 步骤组件注册表：步骤类型 → 懒加载工厂 */
export type StepRegistry = Record<string, StepComponentLoader>;

// ─── Transform 步骤 ───────────────────────────────────────────────────────────

const transformInputSteps: StepRegistry = {
  TableInputMeta: () => import('./transform/input/TableInput.vue'),
  HttpInputMeta: () => import('./transform/input/HttpInput.vue'),
  TextFileInputMeta: () => import('./transform/input/TextFileInput.vue'),
  FixedInputMeta: () => import('./transform/input/FixedInput.vue'),
  MongoDbInputMeta: () => import('./transform/input/MongoDbInput.vue'),
  XmlInputMeta: () => import('./transform/input/XmlInput.vue'),
  DataGridMeta: () => import('./transform/input/DataGrid.vue'),
  RowGeneratorMeta: () => import('./transform/input/RowGenerator.vue'),
  JsonInputMeta: () => import('./transform/input/JsonInput.vue'),
  CsvInputMeta: () => import('./transform/input/CsvInput.vue'),
  ParGzipCsvInputMeta: () => import('./transform/input/ParGzipCsvInput.vue'),
  ExcelInputMeta: () => import('./transform/input/ExcelInput.vue'),
  RandomValueMeta: () => import('./transform/input/RandomValue.vue'),
};

const transformOutputSteps: StepRegistry = {
  DeleteMeta: () => import('./transform/output/TableDelete.vue'),
  HttpOutputMeta: () => import('./transform/output/HttpOutput.vue'),
  XMLOutputMeta: () => import('./transform/output/XmlOutput.vue'),
  SQLFileOutputMeta: () => import('./transform/output/SqlFileOutput.vue'),
  InsertUpdateMeta: () => import('./transform/output/TableInsertUpdate.vue'),
  UpdateMeta: () => import('./transform/output/TableUpdate.vue'),
  TableOutputMeta: () => import('./transform/output/TableOutput.vue'),
  JsonOutputMeta: () => import('./transform/output/JsonOutput.vue'),
  ElasticSearchBulkMeta: () => import('./transform/output/ElasticsearchBulkInsert.vue'),
  ExcelWriterStepMeta: () => import('./transform/output/ExcelWriter.vue'),
  TextFileOutputMeta: () => import('./transform/output/TextFileOutput.vue'),
  SynchronizeAfterMergeMeta: () => import('./transform/output/SynchronizeAfterMerge.vue'),
  MongodbOutputMeta: () => import('./transform/output/MongodbOutput.vue'),
};

const transformConvertSteps: StepRegistry = {
  ValueMapperMeta: () => import('./transform/convert/ValueMapper.vue'),
  SplitFieldToRowsMeta: () => import('./transform/convert/SplitFieldToRows.vue'),
  DenormaliserMeta: () => import('./transform/convert/Denormaliser.vue'),
  StringCutMeta: () => import('./transform/convert/StringCut.vue'),
  UniqueRowsMeta: () => import('./transform/convert/UniqueRows.vue'),
  UniqueRowsByHashSetMeta: () => import('./transform/convert/UniqueRowsByHashSet.vue'),
  ConstantMeta: () => import('./transform/convert/Constant.vue'),
  SelectValuesMeta: () => import('./transform/convert/SelectValues.vue'),
  ReplaceStringMeta: () => import('./transform/convert/ReplaceString.vue'),
  FieldSplitterMeta: () => import('./transform/convert/FieldSplitter.vue'),
  FlattenerMeta: () => import('./transform/convert/Flattener.vue'),
  NormaliserMeta: () => import('./transform/convert/Normaliser.vue'),
  SortRowsMeta: () => import('./transform/convert/SortRows.vue'),
  GroupByMeta: () => import('./transform/convert/GroupBy.vue'),
  CalculatorMeta: () => import('./transform/convert/Calculator.vue'),
  SetValueFieldMeta: () => import('./transform/convert/SetValueField.vue'),
  ConcatFieldsMeta: () => import('./transform/convert/ConcatFields.vue'),
  ValidatorMeta: () => import('./transform/convert/Validator.vue'),
  NullIfMeta: () => import('./transform/convert/NullIf.vue'),
  FormulaMeta: () => import('./transform/convert/Formula.vue'),
  FuzzyMatchMeta: () => import('./transform/convert/FuzzyMatch.vue'),
  RegexEvalMeta: () => import('./transform/convert/RegexEval.vue'),
  CheckSumMeta: () => import('./transform/convert/CheckSum.vue'),
};

const transformProcessSteps: StepRegistry = {
  SwitchCaseMeta: () => import('./transform/process/SwitchCase.vue'),
  DummyTransMeta: () => import('./transform/process/Dummy.vue'),
  MailMeta: () => import('./transform/process/Mail.vue'),
  DetectEmptyStreamMeta: () => import('./transform/process/DetectEmptyStream.vue'),
  DetectLastRowMeta: () => import('./transform/process/DetectLastRow.vue'),
  WriteToLogMeta: () => import('./transform/process/WriteToLog.vue'),
  FilterRowsMeta: () => import('./transform/process/FilterRows.vue'),
  BlockUntilStepsFinishMeta: () => import('./transform/process/BlockUntilStepsFinish.vue'),
};

const transformScriptSteps: StepRegistry = {
  UserDefinedJavaClassMeta: () => import('./transform/shell/UserDefinedJavaClass.vue'),
  JavaScriptMeta: () => import('./transform/shell/JavaScript.vue'),
  ExecSQLMeta: () => import('./transform/shell/ExecSql.vue'),
  SetVariableMeta: () => import('./transform/shell/SetVariable.vue'),
  GetVariableMeta: () => import('./transform/shell/GetVariable.vue'),
  RowsFromResultMeta: () => import('./transform/shell/RowsFromResult.vue'),
  RowsToResultMeta: () => import('./transform/shell/RowsToResult.vue'),
};

const transformLookupSteps: StepRegistry = {
  DatabaseLookupMeta: () => import('./transform/lookup/DatabaseLookup.vue'),
  StreamLookupMeta: () => import('./transform/lookup/StreamLookup.vue'),
  DatabaseJoinMeta: () => import('./transform/lookup/DatabaseJoin.vue'),
  RestMeta: () => import('./transform/lookup/Rest.vue'),
};

const transformConnectSteps: StepRegistry = {
  AppendMeta: () => import('./transform/connect/Append.vue'),
  SortedMergeMeta: () => import('./transform/connect/SortedMerge.vue'),
  MergeJoinMeta: () => import('./transform/connect/MergeJoin.vue'),
  MultiMergeJoinMeta: () => import('./transform/connect/MultiMergeJoin.vue'),
  MergeRowsMeta: () => import('./transform/connect/MergeRows.vue'),
  JoinRowsMeta: () => import('./transform/connect/JoinRows.vue'),
};

const transformStreamingSteps: StepRegistry = {
  RecordsFromStreamMeta: () => import('./transform/streaming/RecordsFromStream.vue'),
  KafkaProducerOutputMeta: () => import('./transform/streaming/KafkaProducerOutput.vue'),
  KafkaConsumerInputMeta: () => import('./transform/streaming/KafkaConsumerInput.vue'),
  JmsProducerMeta: () => import('./transform/streaming/JmsProducer.vue'),
  JmsConsumerMeta: () => import('./transform/streaming/JmsConsumer.vue'),
};

const transformWarehouseSteps: StepRegistry = {
  DimensionLookupMeta: () => import('./transform/warehouse/DimensionLookup.vue'),
  CombinationLookupMeta: () => import('./transform/warehouse/CombinationLookup.vue'),
};

// ─── Job 步骤 ─────────────────────────────────────────────────────────────────

const jobCommonSteps: StepRegistry = {
  JobEntrySpecial: () => import('./job/common/JobEntrySpecial.vue'),
  JobEntryTrans: () => import('./job/common/JobEntryTrans.vue'),
  JobEntrySuccess: () => import('./job/common/JobEntrySuccess.vue'),
  JobEntryDummy: () => import('./job/common/JobEntryDummy.vue'),
  JobEntrySetVariables: () => import('./job/common/JobEntrySetVariables.vue'),
  JobEntryJob: () => import('./job/common/JobEntryJob.vue'),
};

const jobScriptSteps: StepRegistry = {
  JobEntryEval: () => import('./job/shell/JobEntryEval.vue'),
};

const jobConditionSteps: StepRegistry = {
  JobEntrySimpleEval: () => import('./job/condition/JobEntrySimpleEval.vue'),
};

const jobTransferSteps: StepRegistry = {
  JobEntryFTPPUT: () => import('./job/transfer/JobEntryFTPPUT.vue'),
  JobEntryFTP: () => import('./job/transfer/JobEntryFTP.vue'),
  JobEntrySFTPPUT: () => import('./job/transfer/JobEntrySFTPPUT.vue'),
  JobEntrySFTP: () => import('./job/transfer/JobEntrySFTP.vue'),
  JobEntryMail: () => import('./job/transfer/JobEntryMail.vue'),
};

// ─── 合并注册表 ───────────────────────────────────────────────────────────────

/**
 * 完整的步骤组件注册表
 *
 * 包含所有 transform 和 job 步骤类型的懒加载映射。
 * 总计约 80 个步骤组件（含扩展组件）。
 */
export const stepRegistry: StepRegistry = {
  // Transform
  ...transformInputSteps,
  ...transformOutputSteps,
  ...transformConvertSteps,
  ...transformProcessSteps,
  ...transformScriptSteps,
  ...transformLookupSteps,
  ...transformConnectSteps,
  ...transformStreamingSteps,
  ...transformWarehouseSteps,
  // Job
  ...jobCommonSteps,
  ...jobScriptSteps,
  ...jobConditionSteps,
  ...jobTransferSteps,
};

// ─── 辅助函数 ─────────────────────────────────────────────────────────────────

/**
 * 根据步骤类型获取懒加载的 Vue 组件
 *
 * @param stepType - 步骤类型字符串，如 'TableInputMeta'
 * @returns defineAsyncComponent 包装的组件，若类型未注册则返回 fallback 组件
 *
 * @example
 * ```vue
 * <template>
 *   <component :is="getStepComponent('TableInputMeta')" v-bind="stepProps" />
 * </template>
 *
 * <script setup>
 * import { getStepComponent } from '#/components/etl-designer/component-registry';
 * </script>
 * ```
 */
export function getStepComponent(stepType: string): Component {
  const loader = stepRegistry[stepType];

  if (!loader) {
    // 返回一个 fallback 组件，避免画布渲染崩溃
    return defineAsyncComponent(
      () =>
        Promise.resolve({
          default: {
            name: 'UnknownStep',
            template: `<div class="p-4 text-red-500">未注册的步骤类型: ${stepType}</div>`,
          } as any,
        }),
    );
  }

  return defineAsyncComponent(loader);
}

/**
 * 批量预加载指定的步骤组件（用于高频步骤的预取优化）
 *
 * @param stepTypes - 需要预加载的步骤类型数组
 *
 * @example
 * ```ts
 * // 在画布初始化后预加载常用步骤
 * preloadStepComponents(['TableInputMeta', 'TableOutputMeta', 'DummyTransMeta']);
 * ```
 */
export function preloadStepComponents(stepTypes: string[]): void {
  for (const type of stepTypes) {
    const loader = stepRegistry[type];
    if (loader) {
      loader(); // 触发 dynamic import，浏览器会缓存模块
    }
  }
}

/**
 * 获取所有已注册的步骤类型列表
 */
export function getRegisteredStepTypes(): string[] {
  return Object.keys(stepRegistry);
}

/**
 * 检查步骤类型是否已注册
 */
export function isStepRegistered(stepType: string): boolean {
  return stepType in stepRegistry;
}
