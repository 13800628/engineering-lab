import type { ColumnId } from './types';

export const columnOrder: readonly ColumnId[] = ['todo', 'done']

// 移動先を決めるが末尾への移動のみにしている。
// キー入力なのでこれは仕方のなく特定の数値の操作はできるが体験としては良くないか
export function nextColumn<T>(current: T, order: readonly T[]): T | null {
  const index = order.indexOf(current);
  if (index === -1 || order.length < 2) return null;
  return order[(index + 1) % order.length]; 
}