import { useCallback, useReducer, useState } from "react";
import { boardReducer } from "./boardReducer";
import { Card } from "./Card";
import { Column } from "./Column";
import { columnOrder, nextColumn } from "./nextColumn";
import type { BoardState, CardId, ColumnId } from "./types";

const initialState: BoardState = {
  cards: {
    "card-1": { id: "card-1", title: "状態設計を考える" },
    "card-2": { id: "card-2", title: "reducerを書く" },
    "card-3": { id: "card-3", title: "環境を用意" },
  },
  columns: { todo: ["card-1", "card-2"], done: ["card-3"] },
};

const ColumnIds: ColumnId[] = ["todo", "done"];

export function Board() {
  const [state, dispatch] = useReducer(boardReducer, initialState);
  const [title, setTitle] = useState("");
  // ドラッグ中の情報は一時的なものなのでボード自体の状態とは分ける
  const [draggingId, setDraggingId] = useState<CardId | null>(null);
  const [over, setOver] = useState<{
    columnId: ColumnId;
    index: number;
  } | null>(null);
  const [focusId, setFocusId] = useState<CardId | null>(null);
  const [message, setMessage] = useState("");

  const clearFocusId = useCallback(() => setFocusId(null), []);

  const endDrag = () => {
    setDraggingId(null);
    setOver(null);
  };

  const moveToNext = (cardId: CardId, current: ColumnId) => {
    const columnId = nextColumn(current, columnOrder);
    if (columnId === null) return;
    dispatch({
      type: "MOVE_CARD",
      cardId,
      columnId,
      index: state.columns[columnId].length,
    });
    setFocusId(cardId);
    setMessage(`「${state.cards[cardId].title}」を ${columnId} に移動しました`);
  };

  return (
    <main>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          dispatch({ type: "ADD_CARD", cardId: crypto.randomUUID(), title });
          setTitle("");
        }}
      >
        <input
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="新しいカード"
        />
        <button>追加</button>
      </form>

      <div className="board">
        {columnOrder.map((columnId) => {
          const ids = state.columns[columnId];
          const overIndex = over?.columnId === columnId ? over.index : null;
          return (
            <Column
              key={columnId}
              columnId={columnId}
              isDragging={draggingId !== null}
              isOver={overIndex !== null}
              isDropAtEnd={overIndex === ids.length}
              onOver={(index) => setOver({ columnId, index })}
              onLeave={() => setOver(null)}
              onDrop={(index) => {
                // ここでは「どこに落ちたか」を伝えるだけ。移動の判断は reducer が行う
                if (draggingId) {
                  dispatch({
                    type: "MOVE_CARD",
                    cardId: draggingId,
                    columnId,
                    index,
                  });
                }
                // 別の列へ移るとカードのDOMが作り直され、
                // dragend が届かないことがあるので、ここでも後始末する
                endDrag();
              }}
            >
              {ids.map((id, i) => (
                <Card
                  key={id}
                  card={state.cards[id]}
                  isDragging={draggingId === id}
                  isDropBefore={overIndex === i}
                  shouldFocus={focusId === id}
                  onFocused={clearFocusId}
                  onMoveNext={() => moveToNext(id, columnId)}
                  onDragStart={() => setDraggingId(id)}
                  onDragEnd={endDrag} // 列の外で離した場合もここで元に戻る
                  onEdit={(next) =>
                    dispatch({ type: "EDIT_CARD", cardId: id, title: next })
                  }
                  onDelete={() => dispatch({ type: "DELETE_CARD", cardId: id })}
                />
              ))}
            </Column>
          );
        })}
      </div>
    </main>
  );
}
