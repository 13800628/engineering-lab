import { getDropPosition } from "./dropPosition"
import { expect, it } from 'vitest';


it.each([
  [110, 40, 'before'],
  [130, 40, 'after'],
  [120, 40, 'after'],
  [99, 0, 'before'],
  [100, 0, 'after'],
])('y-%i, height=%i → %s', (y, height, expected) => {
  expect(getDropPosition(y, { top: 100, height })).toBe(expected)
})