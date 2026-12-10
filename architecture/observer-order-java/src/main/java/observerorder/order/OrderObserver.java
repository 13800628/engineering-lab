package observerorder.order;

/**
 * 注文側が知ってる唯一の相手を表すのがこのインターフェース
 * 疎結合のためのインターフェースになっている
 * OrderObserver
 */
public interface OrderObserver {
  void onEvent(OrderEvent event);
}
