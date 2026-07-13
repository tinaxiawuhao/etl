import dayjs from 'dayjs';

function formatDate(value: number | string | undefined, pattern: string) {
  if (!value) return '-';
  const date = dayjs(value);
  return date.isValid() ? date.format(pattern) : String(value);
}

export function formatDateTime(value?: number | string) {
  return formatDate(value, 'YYYY-MM-DD HH:mm:ss');
}

export function formatDateOnly(value?: number | string) {
  return formatDate(value, 'YYYY-MM-DD');
}

export function formatTaskDate(value?: number | string) {
  return formatDateTime(value);
}
