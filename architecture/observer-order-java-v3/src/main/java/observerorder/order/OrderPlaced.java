package observerorder.order;

/**
 * OrderPlaced
 */
public record OrderPlaced(String orderId, String customerId, int amount) implements OrderEvent {

  public OrderPlaced {
    if (orderId == null || orderId.isBlank()) {
      throw new IllegalArgumentException("oederId must not be blank");
    }
    if (customerId == null || customerId.isBlank()) {
      throw new IllegalArgumentException("customerId must not be blank");
    }
    if (amount <= 0) {
      throw new IllegalArgumentException("amount must be poitive: " + amount);
    }
  }
}