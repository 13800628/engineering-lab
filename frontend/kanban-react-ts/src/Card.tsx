import { useState } from "react";
import type { Card as CardData } from "./types";

type Props = {
  card: CardData;
  isDragging: boolean;
  isDropBefore: boolean;
  onDragStart: () => void;
  onDragEnd: () => void;
  onEdit: (title: string) => void;
  onDelete: () => void;
};

export function Card(props: Props) {
  const { card } = props;
  // 編集中の下書きはこのカードだけの関心事なので、ボードの状態に入れない。
  // null は「編集していない」を表す。
  const [draft, setDraft] = useState<string | null>(null);

  const className = [
    "card",
    props.isDragging && "dragging",
    props.isDropBefore && "drop-before",
  ]
    .filter(Boolean)
    .join(" ");

  return (
    <li
      className={className}
      data-card
      // 編集中にドラッグが始まると文字選択ができないので無効にする
      draggable={draft === null}
      onDragStart={(e) => {
        // Firefox の古い版はデータがないとドラッグが始まらないため、入れておく
        e.dataTransfer.setData("text/plain", card.id);
        e.dataTransfer.effectAllowed = "move";
        props.onDragStart();
      }}
      onDragEnd={props.onDragEnd}
    >
      {draft === null ? (
        <>
          <span>{card.title}</span>
          <button onClick={() => setDraft(card.title)}>編集</button>
          <button onClick={props.onDelete}>削除</button>
        </>
      ) : (
        <form
          onSubmit={(e) => {
            e.preventDefault(); // ページの再読み込みを防ぐ
            props.onEdit(draft);
            setDraft(null);
          }}
        >
          <input
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            autoFocus
          />
          <button>保存</button>
          <button type="button" onClick={() => setDraft(null)}>
            取消
          </button>
        </form>
      )}
    </li>
  );
}
