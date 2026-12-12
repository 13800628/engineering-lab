package observerorder.order;

// 注文の下書き処理を担う
public record OrderDraftSaved(String orderId, String customerId, int quantity, int amount) implements OrderEvent {

  // コンパクトコンストラクタで生成の段階例外は弾く
  public OrderDraftSaved {
    // 注文ID
    if (orderId == null || orderId.isBlank()) {
      throw new IllegalArgumentException("orderId must not be blanl");
    }
    // 顧客ID
    if (customerId == null || customerId.isBlank()) {
      throw new IllegalArgumentException("customerId must not be blank");
    }
    // 数量
    if (quantity <= 0) {
      throw new IllegalArgumentException("quantity must be positive: " + quantity);
    }
    // 合計金額
    if (amount <= 0) {
      throw new IllegalArgumentException("amount must be positive: " + amount);
    }
  }
}