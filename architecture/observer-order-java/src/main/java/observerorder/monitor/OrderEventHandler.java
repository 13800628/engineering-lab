package main.java.observerorder.monitor;

import main.java.observerorder.order.OrderEvent;

@FunctionalInterface
public interface OrderEventHandler {
  void handle(OrderEvent event);
}
