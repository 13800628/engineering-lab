package observerorder.order;

public record OrderCancelled(String orderId, String customerId, int amount)
    implements OrderEvent {

  // 不正なイベントを作らせないための検証(OrderPlaced と同じ考え方)。
  public OrderCancelled {
    if (orderId == null || orderId.isBlank()) {
      throw new IllegalArgumentException("orderId must not be blank");
    }
    if (customerId == null || customerId.isBlank()) {
      throw new IllegalArgumentException("customerId must not be blank");
    }
    if (amount <= 0) {
      throw new IllegalArgumentException("amount must be positive: " + amount);
    }
  }
}