import { describe, expect, it } from 'vitest';

import {
  createDatabaseLookupFieldMappings,
  createTableFieldMappings,
  createTableFieldMappingsWithEmptySource,
  createTableFieldMappingsWithUpdate,
  createTableFieldMappingsWithUpdateType,
  createTableSearchMappings,
  extractTableFieldTemplate,
  restoreTableFieldTemplate,
} from './tableFieldTemplate';

describe('table field template', () => {
  it('extracts target field template from table column labels', () => {
    expect(
      extractTableFieldTemplate([
        { label: 'id【INTEGER】' },
        { label: 'name【VARCHAR】' },
      ]),
    ).toEqual(['id', 'name']);
  });

  it('creates editable mappings without mutating field template', () => {
    const targetFields = ['id', 'name'];
    const fieldMappingData = createTableFieldMappings(targetFields);
    const searchMappingData = createTableSearchMappings(targetFields);

    fieldMappingData.splice(0, 1);
    searchMappingData.splice(0, 1);

    expect(targetFields).toEqual(['id', 'name']);
    expect(fieldMappingData).toEqual([{ target: 'name', source: null }]);
    expect(searchMappingData).toEqual([
      {
        target: 'name',
        condition: null,
        source: null,
        source2: null,
      },
    ]);
  });

  it('supports lookup, update and updateType mapping defaults', () => {
    expect(createDatabaseLookupFieldMappings(['id'])).toEqual([
      {
        target: 'id',
        fieldName: 'id',
        defaultValue: null,
        category: null,
      },
    ]);
    expect(createTableFieldMappingsWithEmptySource(['id'])).toEqual([
      { target: 'id', source: '' },
    ]);
    expect(createTableFieldMappingsWithUpdate(['id'])).toEqual([
      { target: 'id', source: null, update: null },
    ]);
    expect(createTableFieldMappingsWithUpdateType(['id'])).toEqual([
      { target: 'id', source: '', updateType: 0 },
    ]);
  });

  it('restores field template from saved mapping rows', () => {
    expect(
      restoreTableFieldTemplate([
        { target: 'id' },
        { target: null },
        { fieldName: 'name' },
      ]),
    ).toEqual(['id', 'name']);
  });
});
