# observer-order

## 目的

「注文」と「通知」が互いを知らない状態にし、間に監視役(Monitor)を置いてイベントを中継する構成で、
Observerパターンの基本(登録・解除・通知・疎結合)を学ぶ。

## 技術・バージョン

- 言語/ランタイム: Java / JDK 25(LTS)
- ビルドツール: Gradle 9.9.3(Kotlin DSL、Gradle Wrapper 同梱)
- 主要ライブラリ: 本体は標準ライブラリのみ。テストのみ JUnit 5.14.5

## 選定理由

- **JDK 25**: 最新のLTS。sealed interface、record、パターンマッチング switch が使える。
- **Gradle 9.9.3(Kotlin DSL)**: 実験開始時点の最新安定版。Kotlin DSL は型安全でIDEの補完が効き、
  設定ファイルも短くなる。Groovy DSL でも動くが、補完の効きやすさを優先した。
- **JUnit 5.14.5**: JUnit 6 も出ているが、今回は依頼どおり 5 系の最新を採用した。
- **標準ライブラリのみ**: 学ぶのは Observer の構造そのものなので、フレームワークやイベントバス系の
  ライブラリは使わない。
- **Wrapper 同梱**: Gradle が入っていない環境でも `./gradlew` だけで動く。他の実験にも依存しない。
- **Monitor を挟む構成**: 注文側から通知側へ直接イベントを渡す案もあるが、履歴・件数・失敗記録を
  一か所に集められ、通知側の例外も隔離できるため、中間に置いた。
  その代わり、クラスが1つ増え、間接的で追いにくくなる。

## 構成

```
observer-order-java/
├── settings.gradle.kts / build.gradle.kts   ビルド設定(JDK 25、JUnit、run の設定)
├── gradlew, gradlew.bat, gradle/wrapper/    Gradle Wrapper
└── src/
    ├── main/java/observerorder/
    │   ├── Main.java                        デモ。全パッケージをつなぐ唯一の場所
    │   ├── order/                           注文側(通知側を知らない)
    │   │   ├── OrderEvent.java              sealed interface。全イベントの共通型
    │   │   ├── OrderPlaced.java             注文確定イベント(record、生成時に検証)
    │   │   ├── OrderCancelled.java          キャンセルイベント(record、生成時に検証)
    │   │   ├── OrderObserver.java           注文側が知る唯一の相手(インターフェース)
    │   │   └── OrderService.java            注文の作成・キャンセルと、Observer への通知
    │   ├── monitor/                         監視役
    │   │   ├── OrderEventHandler.java       通知側が実装するインターフェース
    │   │   ├── HandlerFailure.java          ハンドラの失敗の記録(record)
    │   │   └── OrderMonitor.java            履歴・件数・失敗の記録、ハンドラへの中継と例外の隔離
    │   └── notification/                    通知側
    │       ├── EmailNotifier.java           メール通知(送信せず記録のみ)
    │       └── PointService.java            ポイントの加算・減算(顧客ごとにMapで保持)
    └── test/java/observerorder/
        ├── order/OrderEventTest.java        不正値がレコード生成時に弾かれる
        ├── order/OrderServiceTest.java      登録順・解除・通知中の登録変更・キャンセルのエラー
        ├── monitor/OrderMonitorTest.java    履歴・件数・例外の隔離・ハンドラの追加
        ├── notification/PointServiceTest.java  ポイントの加算・減算
        └── notification/EmailNotifierTest.java メールの記録と、失敗が0件であること
```

依存の向き: `notification → monitor → order`(`notification → order` もあり)。`order` は誰にも依存しない。

## 実行方法

```bash
# 初回のみ: Gradle Wrapper を生成(手元に Gradle が必要。以降は不要)
gradle wrapper --gradle-version 9.9.3

./gradlew test             # テスト(再実行したいときは --rerun)
./gradlew -q run           # デモの実行(-q で Gradle のログを抑える)

# 依存の向きの確認(何も表示されなければ、注文側は通知側を知らない)
grep -rn "import observerorder\.\(monitor\|notification\)" src/main/java/observerorder/order
```

ポート番号など、ネットワークに関する設定はない。

## 学習ポイント

- **Observerの基本形**: 登録・解除・通知。通知のループ中にリストが変わると
  `ConcurrentModificationException` になる、または通知が静かに抜ける。
  `List.copyOf` のスナップショットで避ける(その代わり、通知中に解除された相手も今回のイベントは受け取る)。
- **注文側が通知側を知らない価値**: 通知を足しても `OrderService` を変えなくてよい。
- **Monitor を中間に置く理由と例外の隔離**: 1つのハンドラの失敗で他への通知を止めない。
  握りつぶさず `failures()` に記録する。catch するのは `RuntimeException` まで(Error は隠さない)。
- **sealed interface + record + パターンマッチング switch**: `default` を書かずに済み、
  イベントを足すと switch の直し忘れがコンパイルエラーになる。
- **イベントを不変にする理由**: 複数の相手と履歴が同じインスタンスを共有するため、
  書き換えられると後続や履歴が影響を受ける。
- **無効な状態を作らせない**: レコードのコンパイクトコンストラクタで検証する。

## 結果・気づき

- オブサーバ自体の挙動や設計についても多く学ぶことができたが、それ以上に依存の向きや各関数やクラスでの依存度や依存の過負荷などを考える練習にもなったかなと思う。
- 抽象クラスを作成するのか、インターフェースの導入でのポリモーフィズムを実現させるのかで悩むことができて新たな気づきになった。
- コンパクトコンストラクタについて
- テーブル駆動におけるコードの簡略化
- イベントを使うことでの結合度の低下(今回だとこのイベントがインターフェースに)
