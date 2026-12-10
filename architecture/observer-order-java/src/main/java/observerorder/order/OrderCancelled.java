package observerorder.order;

/**
 * 注文がキャンセルされた際のイベント
 * ポイントの減算などで通知側と注文側とで強い依存関係を防ぐためamoustをもつ
 * OrderCancelled
 * 
 * @param orderId
 * @param customerId
 * @param amount
 */

public record OrderCancelled(String orderId, String customerId, int amount) implements OrderEvent {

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
