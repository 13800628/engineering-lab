package observerorder.order;

public record OrderDraftSaved(String orderId, String customerId, int quantity, int amount) implements OrderEvent {

  public OrderDraftSaved {
    if (orderId == null || orderId.isBlank()) {
      throw new IllegalArgumentException("orderId must not be blanl");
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