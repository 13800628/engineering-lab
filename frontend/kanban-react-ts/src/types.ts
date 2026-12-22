export type CardId = string;
export type ColumnId = 'todo' | 'done';

export type Card = { id: CardId; title: string };

export type BoardState = {
  cards: Record<CardId, Card>;
  columns: Record<ColumnId, CardId[]>;
};