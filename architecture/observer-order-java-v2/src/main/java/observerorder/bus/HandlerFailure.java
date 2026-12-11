package observerorder.bus;

import observerorder.order.OrderEvent;

public record HandlerFailure(OrderEvent event, EventHandler<?> handler, RuntimeException cause) {
}