import { expect, it } from "vitest";
import { nextColumn } from "./nextColumn";

it.each([
  ['次の列へ', 'a', ['a', 'b', 'c'], 'd'],
  ['末尾から先頭へ', 'c', ['a', 'b', 'c'], 'a'],
  ['列が一つ', 'a', ['a'], null],
  ['配列にない', 'x', ['a', 'b'], null],
])('%s', (_name, current, order, expected) => {
  expect(nextColumn(current, order)).toBe(expected);
});