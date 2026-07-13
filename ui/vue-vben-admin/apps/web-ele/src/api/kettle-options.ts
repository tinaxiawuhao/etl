import { requestClient } from '#/api/request';

export interface KettleOption {
  label: string;
  value: number | string;
}

export type KettleOptionKey =
  | 'calculator.calculation-types'
  | 'condition.functions'
  | 'conversion.date-formats'
  | 'conversion.formats'
  | 'conversion.number-formats'
  | 'database.lookup-conditions'
  | 'denormaliser.aggregate-types'
  | 'dimension-lookup.start-date-alternatives'
  | 'dimension-lookup.update-types'
  | 'excel-input.spreadsheet-types'
  | 'excel-writer.builtin-formats'
  | 'excel-writer.existing-target-modes'
  | 'excel-writer.row-writing-methods'
  | 'group-by.aggregate-types'
  | 'json-output.operation-types'
  | 'job-set-variable.scopes'
  | 'job-ftp.file-exists-actions'
  | 'job-simple-eval.boolean-conditions'
  | 'job-simple-eval.field-types'
  | 'job-simple-eval.number-conditions'
  | 'job-simple-eval.string-conditions'
  | 'job-simple-eval.value-types'
  | 'logging.levels'
  | 'merge-join.types'
  | 'multi-merge-join.types'
  | 'random-value.types'
  | 'rest.application-types'
  | 'rest.http-methods'
  | 'set-variable.scopes'
  | 'technical-key.creation-methods'
  | 'value-meta.storage-types'
  | 'value-meta.trim-types'
  | 'value-meta.types';

export type KettleOptionCatalog = Record<KettleOptionKey, KettleOption[]>;

export function fetchKettleOptionsApi() {
  return requestClient.get<KettleOptionCatalog>('/design/kettle-options');
}
