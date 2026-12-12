package observerorder.order;

// 注文確定時のイベント
// 呼ばれる回数が多く引数指定が大変なイメージ
public record OrderPlaced(String orderId, String customerId, int quantity, int amount) implements OrderEvent {

  public OrderPlaced {
    if (orderId == null || orderId.isBlank()) {
      throw new IllegalArgumentException("orderId must not be blank");
    }
    if (customerId == null || customerId.isBlank()) {
      throw new IllegalArgumentException("customerId must not be blank");
    }
    if (quantity <= 0) {
      throw new IllegalArgumentException("quantity must be positive: " + quantity);
    }
    if (amount <= 0) {
      throw new IllegalArgumentException("amount must be positive: " + amount);
    }
  }
}
