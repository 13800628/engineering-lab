package observerorder.order;

// イベントを作るスレッドと処理するスレッドが別になる
public sealed interface OrderEvent permits OrderPlaced, OrderCancelled {

  // どの注文の出来事なのか
  String orderId();
}