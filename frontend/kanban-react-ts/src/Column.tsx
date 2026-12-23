import type { DragEvent, ReactNode } from "react";
import { getDropPosition } from "./dropPosition";
import { ColumnId } from "./types";

type Props = {
  columnId: ColumnId;
  isDragging: boolean;
  isOrver: boolean;
  isDropAtEnd: boolean;
  onOrver: (index: number) => void;
  onLeave: () => void;
  onDrop: (index: number) => void;
  children: ReactNode;
};

// 挿入位置の場所をインデックスで
function getInsertIndex(e: DragEvent<HTMLElement>): number {
  const cards = [...e.currentTarget.querySelectorAll("[data-card]")];
  return cards.filter(
    (el) => getDropPosition(e.clientY, el.getBoundingClientRect()) === "after",
  ).length;
}

export function Column(props: Props) {
  return (
    <section
      className={props.isOrver ? "column over" : "column"}
      onDragOver={(e) => {
        // カード以外のドラッグは受け付けない
        if (!props.isDragging) return;
        e.preventDefault();
        props.onOrver(getInsertIndex(e));
      }}
      onDragLeave={(e) => {
        if (e.currentTarget.contains(e.relatedTarget as Node | null)) return;
        props.onLeave();
      }}
      onDrop={(e) => {
        if (!props.isDragging) return;
        e.preventDefault();
        props.onDrop(getInsertIndex(e));
      }}
    >
      <h2>{props.columnId}</h2>
      <ul className={props.isDropAtEnd ? "drop-end" : ""}>{props.children}</ul>
    </section>
  );
}
