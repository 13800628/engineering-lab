package main.java.observerorder.monitor;

import main.java.observerorder.order.OrderEvent;

public record HandlerFailure(OrderEvent event, OrderEventHandler handler, RuntimeException cause) {

}
