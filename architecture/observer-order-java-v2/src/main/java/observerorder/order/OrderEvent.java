package observerorder.order;

public sealed interface OrderEvent permits OrderDraftSaved, OrderPlaced, OrderCancelled {
  String orderId();
}