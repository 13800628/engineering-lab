package observerorder.order;

// 注文側が唯一知っている相手として表すインターフェース
// OrderServiceとEventBusの結合度を下げる
@FunctionalInterface
public interface OrderObserver {

  void onEvent(OrderEvent event);
}