import { describe, expect, it } from 'vitest';

import fs from 'node:fs';
import path from 'node:path';

function read(relativePath: string) {
  return fs.readFileSync(
    path.resolve(import.meta.dirname, relativePath),
    'utf8',
  );
}

function expectOptionKey(source: string, key: string) {
  expect(source).toMatch(
    new RegExp(
      `useKettleOptions\\(\\s*['"]${key.replaceAll('.', '\\.')}['"],?\\s*\\)`,
    ),
  );
}

const trimConsumerPaths = [
  'transform/convert/ConcatFields.vue',
  'transform/convert/FieldSplitter.vue',
  'transform/input/CsvInput.vue',
  'transform/input/ExcelInput.vue',
  'transform/input/JsonInput.vue',
  'transform/input/ParGzipCsvInput.vue',
  'transform/output/TextFileOutput.vue',
  'transform/shell/GetVariable.vue',
];

const databaseConditionConsumerPaths = [
  'transform/lookup/DatabaseLookup.vue',
  'transform/output/SynchronizeAfterMerge.vue',
  'transform/output/TableDelete.vue',
  'transform/output/TableInsertUpdate.vue',
  'transform/output/TableUpdate.vue',
];

describe('Kettle option migration', () => {
  it('does not keep migrated option arrays in production sources', () => {
    const constants = read('constants.ts');
    const calculator = read('transform/convert/Calculator.vue');
    const groupBy = read('transform/convert/GroupBy.vue');
    const filterRows = read('transform/process/FilterRows.vue');
    const writeToLog = read('transform/process/WriteToLog.vue');
    const excelWriter = read('transform/output/ExcelWriter.vue');
    const textFileOutput = read('transform/output/TextFileOutput.vue');
    const trimConsumers = trimConsumerPaths.map(read);
    const conditionConsumers = databaseConditionConsumerPaths.map(read);

    expect(constants).not.toContain('export const KETTLE_DATA_TYPES');
    expect(constants).not.toContain('export const DATE_FORMATS');
    expect(constants).not.toContain('export const LOG_LEVELS');
    expect(calculator).not.toMatch(/const\s+calcTypes\s*=\s*\[/);
    expect(groupBy).not.toMatch(/const\s+aggregateTypes\s*=\s*\[/);
    expect(filterRows).not.toMatch(/const\s+functions\s*=\s*\[/);
    expect(writeToLog).not.toMatch(/const\s+logLevels\s*=\s*\[/);
    expect(excelWriter).not.toMatch(
      /const\s+(categories|dateFormats|fieldFormats)\s*=\s*\[/,
    );
    expect(textFileOutput).not.toMatch(
      /const\s+(categories|fieldFormats|trimTypeOptions)\s*=\s*\[/,
    );
    for (const consumer of trimConsumers) {
      expect(consumer).not.toMatch(
        /const\s+(removeBlankOptions|trimTypeOptions|trimValues)\s*=\s*\[/,
      );
    }
    for (const consumer of conditionConsumers) {
      expect(consumer).not.toMatch(/const\s+conditions\s*=\s*\[/);
    }
    expect(read('transform/convert/SelectValues.vue')).not.toMatch(
      /const\s+binaries\s*=\s*\[/,
    );
    expect(read('transform/input/RandomValue.vue')).not.toMatch(
      /const\s+categories\s*=\s*\[/,
    );
    expect(read('transform/convert/Denormaliser.vue')).not.toMatch(
      /const\s+aggs\s*=\s*\[/,
    );
    expect(read('transform/connect/MultiMergeJoin.vue')).not.toMatch(
      /const\s+joinTypes\s*=\s*\[/,
    );
    expect(read('transform/lookup/Rest.vue')).not.toMatch(
      /const\s+(methods|applicationTypes)\s*=\s*\[/,
    );
    expect(read('transform/input/ExcelInput.vue')).not.toMatch(
      /const\s+spreadSheetTypeOptions\s*=\s*\[/,
    );
    expect(read('transform/output/JsonOutput.vue')).not.toMatch(
      /const\s+targetModes\s*=\s*\[/,
    );
    expect(read('transform/shell/SetVariable.vue')).not.toMatch(
      /const\s+scopes\s*=\s*\[/,
    );
    expect(read('transform/warehouse/CombinationLookup.vue')).not.toMatch(
      /const\s+keyGenerateTypeOptions\s*=\s*\[/,
    );
    const combinationLookup = read(
      'transform/warehouse/CombinationLookup.vue',
    );
    const dimensionLookup = read('transform/warehouse/DimensionLookup.vue');
    expect(combinationLookup).not.toContain('CREATION_METHOD_');
    expect(dimensionLookup).not.toContain('CREATION_METHOD_');
    expect(dimensionLookup).not.toMatch(
      /const\s+(keyGenerateTypeOptions|altStartDateOptions|updateTypeOptions)\s*=\s*\[/,
    );
    expect(read('job/condition/JobEntrySimpleEval.vue')).not.toMatch(
      /const\s+(modes|categories)\s*=\s*\[/,
    );
    expect(read('job/common/JobEntrySetVariables.vue')).not.toMatch(
      /const\s+scopeOptions\s*=\s*\[/,
    );
    expect(read('job/transfer/JobEntryFTP.vue')).not.toMatch(
      /const\s+(dateFormats|existFileOptions)\s*=\s*\[/,
    );
    expect(excelWriter).not.toMatch(/const\s+outputModes\s*=\s*\[/);
  });

  it('uses the backend catalog for representative selectors', () => {
    const trimConsumers = trimConsumerPaths.map(read);
    const conditionConsumers = databaseConditionConsumerPaths.map(read);
    const excelWriter = read('transform/output/ExcelWriter.vue');
    expect(read('transform/convert/Constant.vue')).toContain(
      "useKettleOptions('value-meta.types')",
    );
    expect(read('transform/process/FilterRows.vue')).toContain(
      "useKettleOptions('condition.functions')",
    );
    expect(read('transform/convert/GroupBy.vue')).toContain(
      "useKettleOptions(\n  'group-by.aggregate-types'",
    );
    expect(read('transform/convert/Calculator.vue')).toContain(
      "useKettleOptions('calculator.calculation-types')",
    );
    expect(read('transform/process/WriteToLog.vue')).toContain(
      "useKettleOptions('logging.levels')",
    );
    expect(read('transform/output/ExcelWriter.vue')).toMatch(
      /useKettleOptions\(\s*'excel-writer\.builtin-formats',?\s*\)/,
    );
    expect(read('transform/output/TextFileOutput.vue')).toContain(
      "useKettleOptions('conversion.formats')",
    );
    expect(read('transform/output/TextFileOutput.vue')).toMatch(
      /useKettleOptions\(\s*'value-meta\.trim-types',?\s*\)/,
    );
    for (const consumer of trimConsumers) {
      expect(consumer).toMatch(
        /useKettleOptions\(\s*'value-meta\.trim-types',?\s*\)/,
      );
    }
    for (const consumer of conditionConsumers) {
      expect(consumer).toContain(
        "useKettleOptions('database.lookup-conditions')",
      );
    }
    expect(read('transform/convert/SelectValues.vue')).toContain(
      "useKettleOptions('value-meta.storage-types')",
    );
    expect(read('transform/input/RandomValue.vue')).toContain(
      "useKettleOptions('random-value.types')",
    );
    expect(read('transform/convert/Denormaliser.vue')).toContain(
      "useKettleOptions('denormaliser.aggregate-types')",
    );
    expect(read('transform/connect/MergeJoin.vue')).toContain(
      "useKettleOptions('merge-join.types')",
    );
    expect(read('transform/connect/MultiMergeJoin.vue')).toContain(
      "useKettleOptions('multi-merge-join.types')",
    );
    expect(read('transform/lookup/Rest.vue')).toContain(
      "useKettleOptions('rest.http-methods')",
    );
    expectOptionKey(
      read('transform/input/ExcelInput.vue'),
      'excel-input.spreadsheet-types',
    );
    expectOptionKey(
      read('transform/output/JsonOutput.vue'),
      'json-output.operation-types',
    );
    expect(read('transform/shell/SetVariable.vue')).toContain(
      "useKettleOptions('set-variable.scopes')",
    );
    expectOptionKey(
      read('transform/warehouse/CombinationLookup.vue'),
      'technical-key.creation-methods',
    );
    const dimensionLookup = read('transform/warehouse/DimensionLookup.vue');
    expectOptionKey(dimensionLookup, 'technical-key.creation-methods');
    expectOptionKey(
      dimensionLookup,
      'dimension-lookup.start-date-alternatives',
    );
    expectOptionKey(dimensionLookup, 'dimension-lookup.update-types');
    const simpleEval = read('job/condition/JobEntrySimpleEval.vue');
    expectOptionKey(simpleEval, 'job-simple-eval.value-types');
    expectOptionKey(simpleEval, 'job-simple-eval.field-types');
    expectOptionKey(simpleEval, 'job-simple-eval.string-conditions');
    expectOptionKey(simpleEval, 'job-simple-eval.number-conditions');
    expectOptionKey(simpleEval, 'job-simple-eval.boolean-conditions');
    expectOptionKey(
      read('job/common/JobEntrySetVariables.vue'),
      'job-set-variable.scopes',
    );
    const jobFtp = read('job/transfer/JobEntryFTP.vue');
    expectOptionKey(jobFtp, 'conversion.date-formats');
    expectOptionKey(jobFtp, 'job-ftp.file-exists-actions');
    expectOptionKey(excelWriter, 'excel-writer.existing-target-modes');
    expectOptionKey(excelWriter, 'excel-writer.row-writing-methods');
  });
});
