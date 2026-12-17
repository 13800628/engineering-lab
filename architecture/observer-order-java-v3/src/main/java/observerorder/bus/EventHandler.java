package observerorder.bus;

import observerorder.order.OrderEvent;

@FunctionalInterface
/**
 * EventHandler
 */
public interface EventHandler<T extends OrderEvent> {

  void handle(T event);
}