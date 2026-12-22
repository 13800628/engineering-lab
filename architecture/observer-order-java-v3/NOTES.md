# observer-order-v3

## 目的

イベントバスを非同期化し、スレッドセーフ、順序保証、別スレッドの例外の扱い、
非同期テストの待ち方を学ぶ。それ以外の機能は学びの主題ではないので、意図的に簡素にした。

## 技術・バージョン

- 言語/ランタイム: Java / JDK 25(LTS)
- ビルドツール: Gradle 9.9.3(Kotlin DSL、Gradle Wrapper 同梱)
- 主要ライブラリ: 本体は標準ライブラリのみ(`java.util.concurrent`)。テストのみ JUnit 5.14.5

## 選定理由

- **JDK 25 / Gradle 9.9.3 / JUnit 5.14.5**: 1回目・2回目と同じ。実験開始時点の最新LTS・最新安定版
  (JUnit は 5 系の最新)。
- **3つの配送方式を、すべて「ExecutorService のリスト」で実装した**:
  SINGLE_QUEUE は1本のワーカー、PARTITIONED は1本ずつのワーカーをN個(各自が専用キュー)、
  UNORDERED はN本で1つの共有キュー。違いは「どのキューに入れるか」だけなので、
  方式の差が構造として見える。自前のスレッド管理やキューは書かない。
- **購読リスト・Observer リストは `CopyOnWriteArrayList`**: 登録は起動時に数回(書きが少ない)、
  配送のたびに全員を走査する(読みが多い)。走査中に登録されても安全。v1/v2 で自前で書いていた
  `List.copyOf` のスナップショットを、標準部品が肩代わりする。
- **履歴・失敗の記録は `ConcurrentLinkedQueue`**: こちらは逆に「追加が中心」。
  CopyOnWriteArrayList だと追加のたびに全体をコピーして、件数が増えるほど遅くなる。
- **注文状態とポイントは `ConcurrentHashMap`**: 書きも多く、別の注文を同時に操作するスレッド同士が
  待ち合わない。`putIfAbsent` / `compute` / `merge` で「確認して更新」を1つの不可分な操作にできる。
- **タスクの投入は `submit` ではなく `execute`**: `submit` だと例外が Future の中に入り、
  Future を見ない限り誰にも気づかれない。
- **ワーカーは非デーモン(既定)のまま**: `close()` を忘れるとプログラムが止まらないが、
  デーモンにすると、main 終了時にキューのイベントが黙って消える。
  「止まる」は気づけるバグ、「消える」は気づけないバグなので、前者を選んだ。
- **close の待ち時間は30秒で打ち切る**: 無限に待つと、終わらないワーカーがいるとき、
  プログラムが永遠に止まる。時間切れで強制終了し、例外にする。
- **`unsubscribe` と下書き・状態遷移・メール通知は削った**: 学びの主題ではないため
  (非同期の学びには、subscribe だけで足りる)。
- **探索的テストを `@Tag("exploratory")` で分離した**: 非決定的な観察や、約30秒かかる
  シナリオを含むため、通常の `./gradlew test` に混ぜると環境によって不安定になる。

## 構成

```
observer-order-java-v3/
├── settings.gradle.kts / build.gradle.kts   ビルド設定(通常の test と、exploratoryTest タスク)
├── gradlew, gradlew.bat, gradle/wrapper/    Gradle Wrapper
└── src/
    ├── main/java/observerorder/
    │   ├── Main.java                        3方式に同じ大量の注文を流す比較デモ
    │   ├── order/                           注文側(bus / notification を知らない)
    │   │   ├── OrderEvent.java              sealed interface(OrderPlaced / OrderCancelled)
    │   │   ├── OrderPlaced.java             注文確定イベント(record、生成時に検証)
    │   │   ├── OrderCancelled.java          キャンセルイベント(record、生成時に検証)
    │   │   ├── OrderObserver.java           注文側が知る唯一の相手(インターフェース)
    │   │   └── OrderService.java            スレッドセーフな注文状態、二重確定・二重キャンセルの拒否
    │   ├── bus/                             非同期イベントバス
    │   │   ├── DeliveryMode.java            配送方式の enum(各方式の仕組みと順序保証をコメントで説明)
    │   │   ├── EventHandler.java            型 T のイベントを受ける関数型インターフェース
    │   │   ├── HandlerFailure.java          購読者の失敗の記録(スレッド名つき)
    │   │   └── EventBus.java                キュー + ワーカーによる配送、close()、例外の隔離
    │   └── notification/                    購読者
    │       ├── OrderRecorder.java           全イベントの履歴
    │       └── PointService.java            ポイント加算・減算、順序不整合の検出
    └── test/java/observerorder/
        ├── OrderingTest.java                3方式の順序保証/崩れ(3パッケージをまたぐ)
        ├── order/OrderServiceTest.java      単一スレッドの基本動作と、複数スレッドの同時呼び出し
        ├── bus/EventBusTest.java            非同期であること、各方式、例外の隔離、終了処理
        ├── notification/PointServiceTest.java  加算・減算、不整合の記録、並列でも失われない
        └── exploratory/                     探索的テスト(通常の test には含まれない)
            ├── Support.java                 共通部品(観察結果の表示、時間切れ付きの待ち)
            ├── HandlerFailureExploratoryTest.java   同時失敗、Error の扱い
            ├── ShutdownExploratoryTest.java         publish と close の競合、閉じる最中の publish、close の自己待ち
            ├── PartitionExploratoryTest.java        遅い処理、偏り、hashCode の衝突・極端な値
            ├── UnexpectedDataExploratoryTest.java   null、重複、順序逆転、二重キャンセル、桁あふれ、変わった注文ID
            └── OrderRaceExploratoryTest.java        別スレッドのキャンセルが通知を追い越す
```

依存の向き: `notification → bus → order`(`notification → order` もあり)。`order` は誰にも依存しない。

## 実行方法

```bash
# 初回のみ: Gradle Wrapper を生成(手元に Gradle が必要。以降は不要)
gradle wrapper --gradle-version 9.9.3

# 必ず実験フォルダ(settings.gradle.kts があるフォルダ)の中で実行する
cd architecture/observer-order-java-v3

./gradlew test                  # 通常のテスト(再実行したいときは --rerun)
./gradlew -q run                # 3方式の比較デモ(順序不整合の件数と処理時間)
./gradlew exploratoryTest       # 探索的テストだけ(約30秒かかる。FAILED があってもビルドは成功する)
./gradlew exploratoryTest --tests "*PartitionExploratoryTest"   # 1クラスだけ

# 依存の向きの確認(何も表示されなければ、注文側は bus / notification を知らない)
grep -rn "import observerorder\.\(bus\|notification\)" src/main/java/observerorder/order
```

ポート番号など、ネットワークに関する設定はない。

## 学習ポイント

- **同期呼び出しと非同期配送の違い**: 得るものは「注文の受付が、購読者の処理時間に引きずられない」こと。
  失うものは、例外(呼び出し元に届かない)、順序(方式による)、完了の把握
  (`onEvent` が戻った時点では未処理)、デバッグのしやすさ(スタックが途切れる)。
- **3方式の順序保証**:

  | 方式         | 順序                                                   | 代償                                                                                    |
  | ------------ | ------------------------------------------------------ | --------------------------------------------------------------------------------------- |
  | SINGLE_QUEUE | 全イベントが到着順                                     | 処理が直列で、遅い                                                                      |
  | PARTITIONED  | 同じ orderId の順序だけ(異なる orderId 間は保証しない) | 特定のIDに偏ると1本のワーカーだけが忙しい。同じ担当の別の注文は、遅い処理に巻き込まれる |
  | UNORDERED    | なし                                                   | 同じ注文の OrderCancelled が先に処理されうる(非決定的)                                  |

- **可視性・競合状態**: 他のスレッドが書いた値が見えるとは限らない。`count++` は「読む → 足す → 書く」の
  3段階で、同時に行うと加算が失われる(lost update)。
- **check-then-act**: `ConcurrentHashMap` の個々のメソッドが安全でも、「確認してから更新」の
  2段階は安全でない。`putIfAbsent`(二重確定の拒否)、`compute`(二重キャンセルの拒否)、
  `merge`(ポイントの加算)で、1つの不可分な操作にする。
- **コレクションの使い分け**: 「読みが多く書きが少ない」なら `CopyOnWriteArrayList`、
  「追加が中心」なら `ConcurrentLinkedQueue`、「読み書きが多く、キーで引く」なら `ConcurrentHashMap`。
- **別スレッドの例外は呼び出し元に届かない**: 記録して(スレッド名つきで)あとから取得する。
  catch は RuntimeException まで。Error は隠さない(その代償は、探索的テストで確認)。
- **終了処理**: `shutdown`(これ以上受け付けず、キューは最後まで処理)+ `awaitTermination`(完了待ち)。
  `shutdownNow` は残りを捨てるので、正常な終了には使わない。閉じたあとの publish は例外にする。
- **非同期テストの待ち方**: `Thread.sleep` は使わない(短いと不安定、長いと遅く、適切な長さはマシン次第)。
  `close()`(awaitTermination)なら「全部終わった瞬間」に戻り、ワーカーの書き込みがテスト側から
  確実に見える(happens-before)。途中の条件を待つなら `CountDownLatch`(必ず時間切れを付ける)。
- **競合を起こすテストの作り方**: `CountDownLatch` で「全員が準備できてから一斉に開始」しないと、
  スレッドが順に走って競合が起きない。1回の競合では運よく通るので、新しい注文IDで何度も繰り返す。
- **探索的テストの assert の区分**:
  - 【不変条件】破れたらバグ(例: 受け付けたイベントは必ず処理される)
  - 【現状の記録】今の挙動を固定しているだけ。落ちたら「挙動が変わった」合図で、必ずしもバグではない
    (例: Error は failures に記録されない)
  - 【観察のみ】非決定的で、assert しない。`[observe]` の行で件数を表示する(例: 順序が崩れた件数)
- **状態の更新と通知は別操作**: `OrderService` で状態の更新を不可分にしても、
  「更新してから通知する」全体は不可分でない。別のスレッドが同じ注文を同時に操作すると、
  PARTITIONED でも通知の順序は保証できない。実務では、アウトボックスパターンなどで対処する。

## 2回目(v2)からの変更

| 区分             | 内容                                                                                                                                                                                                     |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 非同期化         | `EventBus`: 同期呼び出しから、キュー + ワーカーによる配送へ。`DeliveryMode` で3方式を切り替え。`close()`(shutdown + 完了待ち)と、終了後の publish の拒否を追加                                           |
| スレッドセーフ化 | Observer リストと購読リストは `CopyOnWriteArrayList`、失敗の記録・履歴は `ConcurrentLinkedQueue`、注文状態とポイントは `ConcurrentHashMap`(`putIfAbsent` / `compute` / `merge`)                          |
| 変更             | `HandlerFailure` にスレッド名を追加。`OrderService` の Observer 登録を `addIfAbsent` に                                                                                                                  |
| 変更             | `PointService`: 確定済み注文の追跡と、順序不整合の記録を追加(不整合のキャンセルは減算しない)                                                                                                             |
| 変更             | `OrderService`: 状態は「マップにある = 確定、`cancelled` が true = キャンセル済み」に簡素化。キャンセル済みの再キャンセルは `IllegalStateException`                                                      |
| 引き継ぎ         | `OrderObserver`、`EventHandler<T>`、`Class<T>` による型ごとの購読、`isInstance` 配送、例外の隔離(RuntimeException まで)                                                                                  |
| 削った機能       | `OrderDraftSaved`、`OrderStatus`、状態遷移の仕組み、`saveDraft` / `confirmDraft`、`DraftTracker`、`EmailNotifier`、`unsubscribe`、quantity、イベント種類ごとの件数、`OrderRecorder` の switch による網羅 |

## 結果・気づき

- スレッドが増えることでのスレッド自体へのアプローチではなくて増えることに伴うデータの扱いや起きうる状況に対してどのようにアプローチするべきかの方が大切なのではないかなと感じた。
- 同期、非同期はデータ処理やアプローチの種類でしかなく本質はデータやイベントをどのように渡すか。非同期はパフォーマンスや効率は同期処理より格段に上がるが、その分実装に難しさや収束の仕方などの考えることが増えるだけな気がした。
- スレッドセーブのために今回はJavaの提供してくれているものを活用したがそれには事前としてそのライブラリらに対する知識が必要になってくるし知らなかったら同じものを自分という信頼性の低い元から提供することになってしまうのでそこはAIなどを進んで活用しても良いのかなと感じた。
