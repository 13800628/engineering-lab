package main.java.observerorder.order;

import observerorder.order.OrderPlaced;

public sealed interface OrderEvent permits OrderPlaced, OrderCancelled {

  String orderId();
}
