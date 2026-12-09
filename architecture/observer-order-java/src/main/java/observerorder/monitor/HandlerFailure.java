package observerorder.monitor;

import observerorder.order.OrderEvent;

public record HandlerFailure(OrderEvent event, OrderEventHandler handler, RuntimeException cause) {

}
