export interface TableColumnNode {
  label: string;
}

export interface TableFieldMappingRow {
  source: null | string;
  target: null | string;
}

export interface TableFieldMappingWithUpdateRow extends TableFieldMappingRow {
  update: null | string;
}

export interface TableFieldMappingWithUpdateTypeRow {
  source: string;
  target: string;
  updateType: number;
}

export interface TableSearchMappingRow {
  condition: null | string;
  source: null | string;
  source2: null | string;
  target: null | string;
}

export interface DatabaseLookupFieldMappingRow {
  category: null | string;
  defaultValue: null | string;
  fieldName: null | string;
  target: null | string;
}

export interface SavedFieldMappingRow {
  fieldName?: null | string;
  target?: null | string;
}

export function extractTableFieldTemplate(
  columns: TableColumnNode[],
): string[] {
  return columns.map((col) => col.label.split('【')[0] ?? '');
}

export function restoreTableFieldTemplate(
  mappings: SavedFieldMappingRow[],
): string[] {
  return mappings
    .map((item) => item.fieldName || item.target || null)
    .filter((field): field is string => field !== null);
}

export function createTableFieldMappings(
  targetFields: string[],
): TableFieldMappingRow[] {
  return targetFields.map((field) => ({
    target: field,
    source: null,
  }));
}

export function createTableFieldMappingsWithEmptySource(
  targetFields: string[],
): Array<{ source: string; target: string }> {
  return targetFields.map((field) => ({
    target: field,
    source: '',
  }));
}

export function createTableFieldMappingsWithUpdate(
  targetFields: string[],
): TableFieldMappingWithUpdateRow[] {
  return targetFields.map((field) => ({
    target: field,
    source: null,
    update: null,
  }));
}

export function createTableFieldMappingsWithUpdateType(
  targetFields: string[],
): TableFieldMappingWithUpdateTypeRow[] {
  return targetFields.map((field) => ({
    target: field,
    source: '',
    updateType: 0,
  }));
}

export function createDatabaseLookupFieldMappings(
  targetFields: string[],
): DatabaseLookupFieldMappingRow[] {
  return targetFields.map((field) => ({
    target: field,
    fieldName: field,
    defaultValue: null,
    category: null,
  }));
}

export function createTableSearchMappings(
  targetFields: string[],
): TableSearchMappingRow[] {
  return targetFields.map((field) => ({
    target: field,
    condition: null,
    source: null,
    source2: null,
  }));
}
