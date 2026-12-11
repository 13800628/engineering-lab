package observerorder.bus;

import observerorder.order.OrderEvent;

@FunctionalInterface
public interface EventHandler<T extends OrderEvent> {

  void handle(T event);
}