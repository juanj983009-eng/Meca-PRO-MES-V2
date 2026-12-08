export * from '../../api/types';

export function getTomorrowDateString(baseDate?: Date): string {
  const d = baseDate ? new Date(baseDate.getTime()) : new Date();
  d.setDate(d.getDate() + 1);
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}
