package observerorder.bus;

/**
 * DeliveryMode
 * イベント配送の方式、EventBusの作成時に選択
 */
public enum DeliveryMode {

  SINGLE_QUEUE,
  // ワーカーがN本もち、orderIdで担当ワーカーを決める
  // 一本のスレッドでID一つを担当
  PARTITIONED,
  // 複数のワーカーが一つの共通するキューを活用、順序保証なし
  UNORDRED
}