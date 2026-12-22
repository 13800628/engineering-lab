import type { BoardState , CardId, ColumnId } from "./types";

export type BoardAction =
| { type: 'ADD_CARD'; cardId: CardId, title: string }
| { type: 'DELETE_CARD'; cardId: CardId }
| { type: 'EDIT_CARD'; cardId: CardId, title: string }
| { type: 'MOVE_CARD'; cardId: CardId, columnId: ColumnId; index: number }

export function boardReducer(state: BoardState, action: BoardAction): BoardState {
  switch (action.type) {
    case 'ADD_CARD': {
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