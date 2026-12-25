import type { BoardState , CardId, ColumnId } from "./types";

// 判別可能ユニオン型：typeの値で他にどのプロパティがあるかが絞り込まれる。
/**
 * タグ付きユニオン型とは、複数のオブジェクトを|(ユニオン)で束つつ、全メンバー共通のタグ(判別用のプロパティ)を持たせることで条件分岐などだけで型を絞り込ませるパターン
 */
export type BoardAction =
| { type: 'ADD_CARD'; cardId: CardId, title: string }
| { type: 'DELETE_CARD'; cardId: CardId }
| { type: 'EDIT_CARD'; cardId: CardId, title: string }
| { type: 'MOVE_CARD'; cardId: CardId, columnId: ColumnId; index: number }

// 不正な操作では例外ではなく元のstateを返す(元の位置に戻る)
// stateは直接変更ではなく変える部分だけ新規作成
export function boardReducer(state: BoardState, action: BoardAction): BoardState {
  switch (action.type) {
    case 'ADD_CARD': {
      // IDは外で作ってもらってここではただもらうだけ
      const { cardId } = action;
      const title = action.title.trim();
      if (!title || Object.hasOwn(state.cards, cardId)) return state;
      return {
        cards: { ...state.cards, [cardId]: { id: cardId, title } },
        columns: { ...state.columns, todo: [...state.columns.todo, cardId] },
      };
    }
    case 'DELETE_CARD': {
      const { cardId } = action;
      if (!Object.hasOwn(state.cards, cardId)) return state;
      const { [cardId]: _removed, ...cards } = state.cards;
      return {
        cards,
        columns: {
          todo: state.columns.todo.filter((id) => id !== cardId),
          done: state.columns.done.filter((id) => id !== cardId),
        },
      };
    }
    case "EDIT_CARD": {
      const { cardId } = action;
      const title = action.title.trim();
      if (!title || !Object.hasOwn(state.cards, cardId)) return state;
      return {
        ...state,
        cards: { ...state.cards, [cardId]: { id: cardId, title } },
      };
    }
    case "MOVE_CARD": {
      // 移動は全てこのアクションを通す。キー操作を追加する場合でもここがメインに
      const { cardId, columnId, index } = action;
      const sourceId: ColumnId = state.columns.todo.includes(cardId) ? 'todo' : 'done';
      const from = state.columns[sourceId].indexOf(cardId);
      const target = state.columns[columnId];
      if (from === -1) return state;
      if (!Number.isInteger(index) || index < 0 || index > target.length) return state;

      const insertAt = sourceId === columnId && from < index ? index -1 : index;
      if (sourceId === columnId && insertAt === from) return state;
      const source = state.columns[sourceId].filter((id) => id !== cardId);
      const next = sourceId === columnId ? [...source] : [...target];
      next.splice(insertAt, 0, cardId);
      return {
        ...state,
        columns: { ...state.columns, [sourceId]: source, [columnId]: next },
      };
    }
    default: {
      const unreachable: never = action;
      void unreachable;
      return state
    }
  }
}