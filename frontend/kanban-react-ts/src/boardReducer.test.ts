import { describe, expect, it } from 'vitest';
import { boardReducer, type BoardAction } from './boardReducer';
import type { BoardState, ColumnId } from './types';

const createState = (): BoardState => ({
  cards: Object.fromEntries(['a', 'b', 'c', 'd'].map((id) => [id, { id, title: id }])),
  columns: { todo: ['a', 'b', 'c'], done: ['d'] },
});

const move = (cardId: string, columnId: ColumnId, index: number): BoardAction =>
  ({ type: 'MOVE_CARD', cardId, columnId, index });

describe('追加・編集・削除', () => {
  it('todo の末尾に追加する', () => {
    const next = boardReducer(createState(), { type: 'ADD_CARD', cardId: 'e', title: ' new ' });
    expect(next.cards.e).toEqual({ id: 'e', title: 'new' });
    expect(next.columns.todo).toEqual(['a', 'b', 'c', 'e']);
  });

  it('タイトルを編集する', () => {
    const next = boardReducer(createState(), { type: 'EDIT_CARD', cardId: 'a', title: 'x' });
    expect(next.cards.a.title).toBe('x');
  });

  it('削除する。削除後の移動は無視する', () => {
    const next = boardReducer(createState(), { type: 'DELETE_CARD', cardId: 'a' });
    expect(next.cards.a).toBeUndefined();
    expect(next.columns.todo).toEqual(['b', 'c']);
    expect(boardReducer(next, move('a', 'done', 0))).toBe(next);
  });
});

describe('MOVE_CARD', () => {
  it.each([
    ['前→後ろ', move('a', 'todo', 2), ['b', 'a', 'c'], ['d']],
    ['末尾へ', move('a', 'todo', 3), ['b', 'c', 'a'], ['d']],
    ['後ろ→前(先頭)', move('c', 'todo', 0), ['c', 'a', 'b'], ['d']],
    ['別の列の先頭', move('a', 'done', 0), ['b', 'c'], ['a', 'd']],
    ['別の列の末尾', move('a', 'done', 1), ['b', 'c'], ['d', 'a']],
  ])('%s', (_name, action, todo, done) => {
    const state = createState();
    const next = boardReducer(state, action);
    expect(next.columns).toEqual({ todo, done });
    // 元の状態が変わっていないこと
    expect(state).toEqual(createState());
    // カードの数と集合が保たれること
    expect([...next.columns.todo, ...next.columns.done].sort()).toEqual(['a', 'b', 'c', 'd']);
    expect(Object.keys(next.cards).sort()).toEqual(['a', 'b', 'c', 'd']);
  });

  it('空の列へ移動する', () => {
    const emptied = boardReducer(createState(), { type: 'DELETE_CARD', cardId: 'd' });
    expect(boardReducer(emptied, move('a', 'done', 0)).columns.done).toEqual(['a']);
  });

  it.each([
    move('zzz', 'done', 0),
    move('a', 'done', -1),
    move('a', 'done', 2),
    move('a', 'done', 0.5),
    move('a', 'todo', 1), // 自分の直後 = 位置は変わらない
    { type: 'DELETE_CARD', cardId: 'zzz' } as const,
    { type: 'EDIT_CARD', cardId: 'zzz', title: 'x' } as const,
  ])('無効な操作は同じ参照を返す: %o', (action) => {
    const state = createState();
    expect(boardReducer(state, action)).toBe(state);
  });
});