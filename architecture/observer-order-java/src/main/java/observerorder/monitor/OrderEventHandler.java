package observerorder.monitor;

import observerorder.order.OrderEvent;

// 通知側が実装するインターフェース
// 監視側がこれを指定してと定めている
@FunctionalInterface
public interface OrderEventHandler {
  void handle(OrderEvent event);
}
