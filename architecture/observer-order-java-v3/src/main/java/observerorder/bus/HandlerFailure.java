package observerorder.bus;

import observerorder.order.OrderEvent;

/**
 * HandlerFailure
 */
public record HandlerFailure(
    OrderEvent event, EventHandler<?> handler, RuntimeException cause, String threadName) {
}