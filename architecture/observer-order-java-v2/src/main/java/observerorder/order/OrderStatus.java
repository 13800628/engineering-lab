package observerorder.order;

// 注文の状態を表す。
// 遷移はServiceに記述する
public enum OrderStatus {
  DRAFT,
  PLACED,
  CANCELLED
}