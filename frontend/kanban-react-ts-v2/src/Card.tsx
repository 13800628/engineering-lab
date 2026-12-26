import { useEffect, useRef, useState } from "react";
import type { Card as CardData } from "./types";

type Props = {
  card: CardData;
  isDragging: boolean;
  isDropBefore: boolean;
  shouldFocus: boolean;
  onFocused: () => void;
  onMoveNext: () => void;
  onDragStart: () => void;
  onDragEnd: () => void;
  onEdit: (title: string) => void;
  onDelete: () => void;
};

export function Card(props: Props) {
  const { card, shouldFocus, onFocused } = props;
  // 編集中の下書きはこのカードだけの関心事なので、ボードの状態に入れない。
  // null は「編集していない」を表す。
  const [draft, setDraft] = useState<string | null>(null);
  const ref = useRef<HTMLLIElement>(null);

  /**
   * 列が移ると<ul>が変わってしまうため、liを捨てて新しく作成
   * keyは同じ親の中でしか要素を引き継げない、よってフォーカスが失われてしまうのでliの追加（移動）すると(useEffect)にfocusし直す。
   */
  useEffect(() => {
    if (!shouldFocus) return;
    ref.current?.focus();
    onFocused();
  }, [shouldFocus, onFocused]);

  const className = [
    "card",
    props.isDragging && "dragging",
    props.isDropBefore && "drop-before",
  ]
    .filter(Boolean)
    .join(" ");

  return (
    <li
      ref={ref}
      className={className}
      data-card
      tabIndex={0}
      aria-keyshortcuts="Enter"
      onKeyDown={(e) => {
        if (e.key !== "Enter" || e.target !== e.currentTarget) return;
        // 押しっぱなしの連続移動を防ぐ
        if (e.repeat) return;
        props.onMoveNext();
      }}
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
