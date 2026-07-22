import type { ShellContext, StepNode } from './types';

interface StepComponentContext {
  formData: Record<string, any>;
  nextSteps: StepNode[];
  previousSteps: StepNode[];
  shellContext?: ShellContext;
}

const TRANSFORM_WITHOUT_PREVIOUS_STEPS = new Set([
  'ExcelInputMeta',
  'RecordsFromStreamMeta',
]);

const JOB_WITH_PREVIOUS_FIELDS = new Set([
  'JobEntryJob',
  'JobEntrySimpleEval',
  'JobEntryTrans',
]);

const WITH_NEXT_STEPS = new Set([
  'ElasticSearchBulkMeta',
  'ExcelWriterStepMeta',
  'FilterRowsMeta',
  'HttpInputMeta',
  'JmsConsumerMeta',
  'JsonOutputMeta',
  'KafkaConsumerInputMeta',
  'SwitchCaseMeta',
  'SynchronizeAfterMergeMeta',
  'TableInputMeta',
  'TableOutputMeta',
  'TextFileOutputMeta',
  'UpdateMeta',
  'DeleteMeta',
  'InsertUpdateMeta',
  'UserDefinedJavaClassMeta',
  'TextFileInputMeta',
  'FixedInputMeta',
  'MongoDbInputMeta',
  'XmlInputMeta',
  'XMLOutputMeta',
  'SQLFileOutputMeta',
]);

const WITH_SHELL_CONTEXT = new Set([
  'CombinationLookupMeta',
  'CsvInputMeta',
  'DatabaseJoinMeta',
  'DatabaseLookupMeta',
  'DeleteMeta',
  'DimensionLookupMeta',
  'ElasticSearchBulkMeta',
  'ExcelInputMeta',
  'ExcelWriterStepMeta',
  'ExecSQLMeta',
  'HttpOutputMeta',
  'InsertUpdateMeta',
  'JmsConsumerMeta',
  'JobEntryJob',
  'JobEntryTrans',
  'JsonInputMeta',
  'JsonOutputMeta',
  'KafkaConsumerInputMeta',
  'ParGzipCsvInputMeta',
  'SynchronizeAfterMergeMeta',
  'TableInputMeta',
  'TableOutputMeta',
  'TextFileOutputMeta',
  'UpdateMeta',
  'TextFileInputMeta',
  'FixedInputMeta',
  'XmlInputMeta',
  'XMLOutputMeta',
  'SQLFileOutputMeta',
]);

export function buildStepComponentProps(
  stepType: string,
  context: StepComponentContext,
) {
  const result: Record<string, unknown> = {
    formData: context.formData,
  };
  const category = context.shellContext?.category;
  if (
    (category === '2' && !TRANSFORM_WITHOUT_PREVIOUS_STEPS.has(stepType)) ||
    (category === '1' && JOB_WITH_PREVIOUS_FIELDS.has(stepType))
  ) {
    result.previousSteps = context.previousSteps;
  }
  if (WITH_NEXT_STEPS.has(stepType)) {
    result.nextSteps = context.nextSteps;
  }
  if (WITH_SHELL_CONTEXT.has(stepType)) {
    result.shellContext = context.shellContext;
  }
  return result;
}
