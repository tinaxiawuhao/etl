import type { FormSuggestionItem } from './types';

const SQL_START_PATTERN =
  /^\s*(select|with|insert|update|delete|merge|create|alter|drop)\b/i;

const SQL_CLAUSE_KEYWORDS = [
  'left outer join',
  'right outer join',
  'full outer join',
  'left join',
  'right join',
  'inner join',
  'full join',
  'cross join',
  'union all',
  'group by',
  'order by',
  'from',
  'join',
  'where',
  'having',
  'limit',
  'offset',
  'union',
  'on',
  'and',
  'or',
];

interface SqlClauseSegment {
  keyword: string;
  text: string;
}

function isWordBoundary(char: string | undefined) {
  return !char || !/[a-z0-9_$]/i.test(char);
}

function normalizeSqlWhitespace(sql: string) {
  return sql.replaceAll(/\s+/g, ' ').trim();
}

function matchTopLevelKeyword(sql: string, index: number) {
  for (const keyword of SQL_CLAUSE_KEYWORDS) {
    const keywordPattern = keyword.replaceAll(' ', '\\s+');
    const match = new RegExp(`^${keywordPattern}`, 'i').exec(sql.slice(index));
    if (
      match &&
      isWordBoundary(sql[index - 1]) &&
      isWordBoundary(sql[index + match[0].length])
    ) {
      return {
        length: match[0].length,
        value: keyword.toUpperCase(),
      };
    }
  }
  return null;
}

function findTopLevelFrom(sql: string) {
  let quote: null | string = null;
  let depth = 0;
  for (let index = 0; index < sql.length; index += 1) {
    const char = sql[index];
    const previous = sql[index - 1];
    if (quote) {
      if (char === quote && previous !== '\\') {
        quote = null;
      }
      continue;
    }
    if (char === '"' || char === "'" || char === '`') {
      quote = char;
      continue;
    }
    if (char === '(') {
      depth += 1;
      continue;
    }
    if (char === ')') {
      depth = Math.max(0, depth - 1);
      continue;
    }
    if (
      depth === 0 &&
      sql.slice(index, index + 4).toLowerCase() === 'from' &&
      /\s/.test(sql[index - 1] ?? '') &&
      /\s/.test(sql[index + 4] ?? '')
    ) {
      return index;
    }
  }
  return -1;
}

function splitTopLevelFields(fieldsText: string) {
  const fields: string[] = [];
  let quote: null | string = null;
  let depth = 0;
  let start = 0;
  for (let index = 0; index < fieldsText.length; index += 1) {
    const char = fieldsText[index];
    const previous = fieldsText[index - 1];
    if (quote) {
      if (char === quote && previous !== '\\') {
        quote = null;
      }
      continue;
    }
    if (char === '"' || char === "'" || char === '`') {
      quote = char;
      continue;
    }
    if (char === '(') {
      depth += 1;
      continue;
    }
    if (char === ')') {
      depth = Math.max(0, depth - 1);
      continue;
    }
    if (char === ',' && depth === 0) {
      fields.push(fieldsText.slice(start, index).trim());
      start = index + 1;
    }
  }
  fields.push(fieldsText.slice(start).trim());
  return fields.filter(Boolean);
}

function splitTopLevelClauses(sql: string) {
  const segments: SqlClauseSegment[] = [];
  let quote: null | string = null;
  let depth = 0;
  let currentKeyword = '';
  let currentStart = 0;
  for (let index = 0; index < sql.length; index += 1) {
    const char = sql[index];
    const previous = sql[index - 1];
    if (quote) {
      if (char === quote && previous !== '\\') {
        quote = null;
      }
      continue;
    }
    if (char === '"' || char === "'" || char === '`') {
      quote = char;
      continue;
    }
    if (char === '(') {
      depth += 1;
      continue;
    }
    if (char === ')') {
      depth = Math.max(0, depth - 1);
      continue;
    }
    if (depth > 0) {
      continue;
    }
    const keyword = matchTopLevelKeyword(sql, index);
    if (!keyword) {
      continue;
    }
    if (currentKeyword) {
      segments.push({
        keyword: currentKeyword,
        text: sql.slice(currentStart, index).trim(),
      });
    }
    currentKeyword = keyword.value;
    currentStart = index + keyword.length;
    index += keyword.length - 1;
  }
  if (currentKeyword) {
    segments.push({
      keyword: currentKeyword,
      text: sql.slice(currentStart).trim(),
    });
  }
  return segments;
}

function formatFromClause(fromClause: string) {
  const segments = splitTopLevelClauses(normalizeSqlWhitespace(fromClause));
  if (segments.length === 0) {
    return [fromClause];
  }
  return segments.map((segment) => {
    const line = `${segment.keyword} ${segment.text}`.trim();
    return segment.keyword === 'ON' ||
      segment.keyword === 'AND' ||
      segment.keyword === 'OR'
      ? `  ${line}`
      : line;
  });
}

export function previewSuggestionValue(value: unknown) {
  if (typeof value === 'string') {
    return value;
  }
  try {
    return JSON.stringify(value, null, 2);
  } catch {
    return String(value ?? '');
  }
}

export function isSqlSuggestion(suggestion: FormSuggestionItem) {
  const targetPath = suggestion.targetPath.toLowerCase();
  if (targetPath === '$.sql' || targetPath.endsWith('.sql')) {
    return true;
  }
  return (
    typeof suggestion.value === 'string' &&
    SQL_START_PATTERN.test(suggestion.value)
  );
}

export function formatSqlSuggestionPreview(value: unknown) {
  const sql = previewSuggestionValue(value).trim();
  const selectMatch = /^select\s+/i.exec(sql);
  if (!selectMatch) {
    return sql;
  }
  const fromIndex = findTopLevelFrom(sql);
  if (fromIndex < 0) {
    return sql;
  }
  const fields = splitTopLevelFields(sql.slice(selectMatch[0].length, fromIndex));
  if (fields.length <= 1) {
    return sql;
  }
  const fromClause = sql.slice(fromIndex).trim();
  const fieldLines = fields.map((field, index) => {
    const suffix = index < fields.length - 1 ? ',' : '';
    return `  ${field}${suffix}`;
  });
  return ['SELECT', ...fieldLines, ...formatFromClause(fromClause)].join('\n');
}
