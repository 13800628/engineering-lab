# observer-order-v2

## 目的

1回目の Monitor を「型ごとに購読できるイベントバス」に発展させ、
Class<T> によるジェネリクス、型消去とキャストの扱い、
「新しいイベントを足したときの影響範囲」を学ぶ。

## 技術・バージョン

- 言語/ランタイム: Java / JDK 25(LTS)
- ビルドツール: Gradle 9.9.3(Kotlin DSL、Gradle Wrapper 同梱)
- 主要ライブラリ: 本体は標準ライブラリのみ。テストのみ JUnit 5.14.5

## 選定理由

- **JDK 25 / Gradle 9.9.3 / JUnit 5.14.5**: 1回目と同じ。実験開始時点の最新LTS・最新安定版(JUnit は 5 系の最新)。
- **EventBus の内部を「型と処理の組(Subscription)」の1本のリストにした**:
  型ごとの `Map<Class, List<Handler>>` にすると、取り出すときに unchecked キャストと
  `@SuppressWarnings` が必要になり、型をまたいだ登録順も崩れる。
  組で持てば、キャストは `type.cast(event)` の1か所だけで、警告の抑制も不要になる。
- **購読の配線を各購読者の `subscribeTo(EventBus)` に置いた**: 「自分が何に反応するか」を
  購読者の中に閉じ込め、本番(Main)とテストで同じ配線を使うため。
  代わりに、購読者が EventBus を知ることになる(Main に配線を集める案との比較)。
- **OrderRecorder は switch で網羅、EmailNotifier / PointService は型指定の購読**:
  新しいイベントに対して「必ず判断させたい係」と「知らないままでよい係」を使い分けた。
- **状態遷移の検証を OrderService に置いた**: 状態を持つ者が、変更の可否も判断するのが自然で、
  購読者側に検証が散らばるのを避けられる。
- **下書きのキャンセルは範囲外**: 下書きにはポイントが付いていないのに、キャンセルで減算すると
  PointService の残高が負になるため(直すには別イベントの追加などが必要で、この実験の目的から外れる)。

## 構成

```
observer-order-java-v2/
├── settings.gradle.kts / build.gradle.kts   ビルド設定(JDK 25、JUnit、run の設定)
├── gradlew, gradlew.bat, gradle/wrapper/    Gradle Wrapper
└── src/
    ├── main/java/observerorder/
    │   ├── Main.java                        デモ。全パッケージをつなぐ唯一の場所
    │   ├── order/                           注文側(bus / notification を知らない)
    │   │   ├── OrderEvent.java              sealed interface。permits に OrderDraftSaved を追加
    │   │   ├── OrderDraftSaved.java         下書き保存イベント(record、生成時に検証)[新規]
    │   │   ├── OrderPlaced.java             注文確定イベント(record、生成時に検証)
    │   │   ├── OrderCancelled.java          キャンセルイベント(record、生成時に検証)
    │   │   ├── OrderStatus.java             状態 enum(DRAFT / PLACED / CANCELLED)[新規]
    │   │   ├── OrderObserver.java           注文側が知る唯一の相手(インターフェース)
    │   │   └── OrderService.java            注文・下書き・確定・キャンセル、状態遷移の検証、通知
    │   ├── bus/                             イベントバス
    │   │   ├── EventHandler.java            型 T のイベントを受ける関数型インターフェース
    │   │   ├── HandlerFailure.java          購読者の失敗の記録(record)
    │   │   └── EventBus.java                型ごとの購読、isInstance 配送、例外の隔離
    │   └── notification/                    購読者
    │       ├── OrderRecorder.java           全イベントの履歴と件数(switch で網羅)[新規]
    │       ├── DraftTracker.java            下書きの追跡(保存で保持、確定で削除)[新規]
    │       ├── EmailNotifier.java           メール通知(確定・キャンセルのみ購読)
    │       └── PointService.java            ポイント加算・減算(確定・キャンセルのみ購読)
    └── test/java/observerorder/
        ├── order/OrderServiceTest.java        状態遷移の正常系・異常系、登録・解除
        ├── bus/EventBusTest.java              型ごとの購読、isInstance、登録順、解除、例外の隔離
        └── notification/SubscribersTest.java  4つの購読者を本番と同じ配線で確認
```

依存の向き: `notification → bus → order`(`notification → order` もあり)。`order` は誰にも依存しない。

## 実行方法

```bash
# 初回のみ: Gradle Wrapper を生成(手元に Gradle が必要。以降は不要)
gradle wrapper --gradle-version 9.9.3

# 必ず実験フォルダ(settings.gradle.kts があるフォルダ)の中で実行する
cd architecture/observer-order-java-v2

./gradlew test             # テスト(再実行したいときは --rerun)
./gradlew -q run           # デモの実行(-q で Gradle のログを抑える)

# 依存の向きの確認(何も表示されなければ、注文側は bus / notification を知らない)
grep -rn "import observerorder\.\(bus\|notification\)" src/main/java/observerorder/order
```

ポート番号など、ネットワークに関する設定はない。

## 学習ポイント

- **Class<T> による型安全な購読と、型消去**: `subscribe(OrderPlaced.class, handler)` で T が確定し、
  型の取り違えはコンパイルエラーになる。一方、型消去で実行時には T が分からないので、
  `Class<T>` を型の証拠として一緒に保管し、キャストを `type.cast(event)` の1か所に閉じ込める。
- **isInstance と完全一致の違い**: `type.isInstance(event)` はサブタイプも含むので、
  `OrderEvent.class` で購読すれば全イベントが届く。完全一致(`getClass()` の比較)では届かない。
- **関数型インターフェースの利点**: ラムダやメソッド参照(`this::onOrderPlaced`)でそのまま登録できる。
  ただし、メソッド参照は書くたびに別オブジェクトになるので、解除したいものは変数に入れる。
- **配送中の購読変更**: スナップショット(`List.copyOf`)に対してループする。
  通知中に解除されたものも今回のイベントは受け取り、登録されたものは次のイベントから届く。
- **例外の隔離**: 1つの購読者の失敗で配送を止めず、`failures()` に記録する。
  catch は RuntimeException まで(Error は隠さない)。
- **状態遷移の検証を OrderService に置く理由**: 状態を持つ者が判断する。検証を通ったものだけが
  イベントになるので、購読者は「イベントは正しい遷移の結果だ」と信じてよい。
- **下書きのキャンセルを範囲外にした理由**: PointService の残高が負になる問題。
- **新しいイベント(OrderDraftSaved)を足したときの影響範囲**:

  | 区分               | 箇所                                                                                                                             |
  | ------------------ | -------------------------------------------------------------------------------------------------------------------------------- |
  | 変更が必要         | OrderEvent の permits、OrderDraftSaved(新規)、OrderRecorder(switch が網羅されずコンパイルエラー)、DraftTracker(新規)、Main(配線) |
  | 機能追加に伴う変更 | OrderService(下書きの保存・確定そのもの)                                                                                         |
  | 変更が不要         | EmailNotifier、PointService、EventBus、OrderObserver、OrderPlaced、OrderCancelled、HandlerFailure                                |

  型指定の購読は新しいイベントから**隔離**され(EmailNotifier / PointService が変わらない)、
  switch による網羅は新しいイベントを**強制的に意識させる**(OrderRecorder がコンパイルエラーになる)。
  どちらを選ぶかは、その購読者が「知らないままでよい」のか「必ず判断すべき」なのかで決める。

## 1回目(v1)からの変更

| 区分       | 内容                                                                                                                        |
| ---------- | --------------------------------------------------------------------------------------------------------------------------- |
| 削除       | `monitor` パッケージ(OrderMonitor、OrderEventHandler)                                                                       |
| 後継       | OrderMonitor → EventBus(履歴・件数の記録は外した)。OrderEventHandler → EventHandler<T>                                      |
| 移動・変更 | HandlerFailure を `bus` へ。handler の型は `EventHandler<?>`                                                                |
| 新規       | OrderDraftSaved、OrderStatus、OrderRecorder、DraftTracker                                                                   |
| 変更       | OrderEvent(permits に1語)、OrderService(状態管理、saveDraft / confirmDraft、遷移の検証。キャンセルした注文のIDは再利用不可) |
| 変更       | EmailNotifier / PointService: 「全イベントを受けて switch」から「型ごとの購読 + subscribeTo」へ                             |
| 変更       | 件数の取得: `countOf(Class)` から `draftSavedCount()` など3つのメソッドへ                                                   |
| 変更なし   | OrderObserver、OrderPlaced、OrderCancelled、スナップショット通知、例外の隔離の考え方                                        |

## 結果・気づき

- 一時保存の状態を増やしそれに伴う機能も増やし、状態遷移も大切だとも思いながら今回は複雑性を排除するため直線的な遷移に設定した。本来のサービスのコードでは状態遷移はより複雑に多次元的になる可能性が高いため、状態を変える際のプログラムとそれを検証するための部分が大切になるのかなと感じた
- テスト側の失敗でタイポなどはもちろんあったが、今回は呼び出す関数の違いを気づけなかったのがある、確定処理と一時保存処理は内容自体は似たものなので引数の型が同じになっていた。これは揃えた方が認知負荷は落ちるが、エラーやバグの際の調査がコメントなどでナレッジとして周知しておかないと時間がかかってしまう

## 次にやること

- [ ] 意図的にバグを入れ、狙いどおりのテストが落ちることを確認する
  - A: `isInstance` を完全一致(`type == event.getClass()`)にする
  - B: EventBus の try-catch を外す
  - C: EventBus のスナップショットをやめる
  - D: `cancelOrder` から `requireTransition` の行を消す(下書きがキャンセルできてしまう)
  - E: DraftTracker で確定時の削除をやめる
- [ ] コンパイルエラーで気づけるバグを体験する
  - `OrderEvent` の permits に新しい型を足し、OrderRecorder だけがエラーになることを確認する
  - 型の合わない購読(例: `subscribe(OrderPlaced.class, this::onOrderCancelled)`)がコンパイルできないことを確認する
- [ ] 下書きのキャンセルを扱う(別イベント `OrderDraftDiscarded` を足す、など)
- [ ] 3回目の派生: 非同期処理・スレッドセーフ対応
