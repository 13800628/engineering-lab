package observerorder.order;

public sealed interface OrderEvent permits OrderPlaced, OrderCancelled {

  String orderId();
}
