package observerorder.monitor;

import observerorder.order.OrderEvent;

@FunctionalInterface
public interface OrderEventHandler {
  void handle(OrderEvent event);
}
