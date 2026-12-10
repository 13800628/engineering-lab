package observerorder.order;

/**
 * 注文が確定したイベント
 * OrderPlaced
 * 
 * @param orderId
 * @param customerId
 * @param quantity   数量
 * @param amount     合計金額
 */

public record OrderPlaced(String orderId, String customerId, int quantity, int amount) implements OrderEvent {

  // コンパクトコンストラクタ
  // インスタンス生成時に必ず通り検証しておくことで、不正なイベントを防ぐ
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
      throw new IllegalArgumentException("amount must be positie: " + amount);
    }
  }
}