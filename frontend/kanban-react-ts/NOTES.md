# kanban-react-ts

## 目的

カンバンボードを題材に、正規化した状態設計と `useReducer`、HTML標準の Drag and Drop API による列間移動・並べ替えを学ぶ。

## 技術・バージョン

- 言語/ランタイム: TypeScript 7.1.2 / Node.js(^22.12.0 || ^24.0.0 || >=26.0.0)
- ビルドツール: Vite 8.4.5(@vitejs/plugin-react 6.3.1)、npm
- 主要ライブラリ: React 19.3.1、react-dom 19.3.1、Vitest 5.1.2(型定義: @types/react 19.3.4、@types/react-dom 19.3.0)

## 選定理由

- **useReducer:** 移動ロジックを React に依存しない純粋関数にまとめ、単体テストできる。状態管理ライブラリはこの規模では不要。`useState` だけでも作れるが、更新処理がコンポーネントに散らばりやすい。
- **HTML標準の DnD API:** 仕組みを学ぶことが目的。専用ライブラリに比べ、タッチやキーボード操作、アニメーションは自分で用意する必要がある。
- **ドラッグ対象は React の state で保持:** `dataTransfer` の中身は `dragover` 中に読めない。代わりに、別ウィンドウとの間のドラッグには対応できない。
- **Vite / Vitest:** 設定が少なく、同じ系統のツールでそろえられる。

## 構成

| ファイル                   | 役割                                 |
| -------------------------- | ------------------------------------ |
| `package.json`             | 依存とスクリプト                     |
| `tsconfig.json`            | 型チェックの設定                     |
| `vite.config.ts`           | React プラグインの設定               |
| `index.html`               | エントリの HTML                      |
| `src/main.tsx`             | `Board` を描画する                   |
| `src/types.ts`             | カード、列、ボード状態の型           |
| `src/boardReducer.ts`      | 追加・削除・編集・移動のロジック     |
| `src/dropPosition.ts`      | カードの前後どちらに挿入するかの判定 |
| `src/Board.tsx`            | ボードの状態とドラッグ中の状態を持つ |
| `src/Column.tsx`           | ドロップの受け付けと挿入位置の計算   |
| `src/Card.tsx`             | カードの表示・編集・ドラッグ開始     |
| `src/styles.css`           | 見た目と強調表示                     |
| `src/boardReducer.test.ts` | reducer の単体テスト                 |
| `src/dropPosition.test.ts` | 位置判定の単体テスト                 |

## 実行方法

```bash
cd frontend/kanban-react-ts
npm install
npm run dev     # 開発サーバー(既定は http://localhost:5173。使用中なら別の番号になる)
npm test        # 単体テスト
npm run build   # 型チェックとビルド
```

`crypto.randomUUID()` は localhost か HTTPS でのみ使える。LAN の IP を HTTP で開くと、カードの追加が失敗する。

## 学習ポイント

- **正規化:** カードの中身は `cards`、並び順は `columns` に分ける。列間移動は ID の付け替えだけになる。
- **純粋な reducer:** ID の生成は外で行う。React なしでテストできる。
- **イミュータブル更新:** スプレッド構文などで、変える部分だけ新しく作る。無効な操作では同じ参照を返す。
- **index のずれ:** 同じ列で後ろへ動かすときは、自分を抜いた分だけ index を 1 減らす。
- **`dragover`:** `preventDefault()` を呼ばないと `drop` が発生しない。
- **ちらつき:** 子要素への移動でも `dragleave` が発生するので、`relatedTarget` で判定する。挿入線はレイアウトを動かさない `box-shadow` で描く。
- **`dragend`:** 移動で元のカードの DOM が消えると届かないことがあるので、`drop` でも後始末する。
- **網羅性チェック:** 判別可能ユニオン型と `never` で、`case` の書き忘れを型エラーにする。
- **`MOVE_CARD` への一本化:** 別の入力方法を足すときも、dispatch するだけでよい。

## 結果・気づき

- 本質的にはこれまでとあんまり変わりないかなという印象で、データ自体の管理、それを操作するための箇所、ドラッグという操作後のデータの扱いによって整合性の担保。
- 実際の操作はHTML側にあるものを使用したので、今回はデータの処理"後"までの整合性を担保するということかなという印象
- それはユーザーが操作する、かつドラッグ操作という不安定かつ結果が予測しにくいものだからこそのものだから尚更そこの安全性などの担保が必要なのかなと感じた。
