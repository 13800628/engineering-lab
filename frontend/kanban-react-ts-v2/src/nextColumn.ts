import type { ColumnId } from './types';

export const columnOrder: readonly ColumnId[] = ['todo', 'done']

export function nextColumn<T>(current: T, order: readonly T[]): T | null {
  const index = order.indexOf(current);
  if (index === -1 || order.length < 2) return null;
  return order[(index + 1) % order.length]; 
}