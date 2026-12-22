export function getDropPosition(
  mouseY: number,
  rect: { top: number; height: number },
): 'before' | 'after' {
  return mouseY < rect.top + rect.height / 2 ? 'before' : 'after';
}