package observerorder.order;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

// 基本的な処理を管理する。
// 結果をイベントとしてObserverに伝える
public class OrderService {
  // 注文内部のことをprivateにして公開しない
  private record Order(String customerId, int quantity, int amount, OrderStatus status) {
    Order withStatus(OrderStatus newStatus) {
      return new Order(customerId, quantity, amount, newStatus);
    }
  }

  private final List<OrderObserver> obserbers = new ArrayList<>();

  private final Map<String, Order> orders = new HashMap<>();

  public void register(OrderObserver observer) {
    Objects.requireNonNull(observer, "observer must not be null");
    if (!obserbers.contains(observer)) {
      obserbers.add(observer);
    }
  }

  public void unregister(OrderObserver observer) {
    obserbers.remove(observer);
  }

  public Optional<OrderStatus> statusOf(String orderId) {
    return Optional.ofNullable(orders.get(orderId)).map(Order::status);
  }

  // 下書きの保存をする
  // Crateした後にDraftSavedでイベントを発行する
  public void saveDraft(String orderId, String customerId, int quantity, int amount) {
    OrderDraftSaved event = new OrderDraftSaved(orderId, customerId, quantity, amount);
    // 呼び出しの際の引数が多い
    createOrder(orderId, customerId, quantity, amount, OrderStatus.DRAFT);
    notifyObservers(event);
  }

  // 注文の確定(PLACED)
  public void placeOrder(String orderId, String customerId, int quantity, int amount) {
    OrderPlaced event = new OrderPlaced(orderId, customerId, quantity, amount);
    createOrder(orderId, customerId, quantity, amount, OrderStatus.PLACED);
    notifyObservers(event);
  }

  // 下書きを確定状態に遷移させる
  // OrderPlacedを発行する
  public void confirmDraft(String orderId) {
    Order draft = requireOrder(orderId);
    requireTransition(orderId, draft.status(), OrderStatus.PLACED);

    OrderPlaced event = new OrderPlaced(orderId, draft.customerId(), draft.quantity(), draft.amount());
    orders.put(orderId, draft.withStatus(OrderStatus.PLACED));
    notifyObservers(event);
  }

  // 確定した注文をキャンセルに遷移させるもの
  // ロジックが複雑になりそうだったため今回は下書き→キャンセルは実装しない
  public void cancelOrder(String orderId) {
    Order order = requireOrder(orderId);
    requireTransition(orderId, order.status(), OrderStatus.CANCELLED);
    OrderCancelled event = new OrderCancelled(orderId, order.customerId(), order.amount());
    orders.put(orderId, order.withStatus(OrderStatus.CANCELLED));
    notifyObservers(event);
  }

  private void createOrder(String orderId, String customerId, int quantity, int amount, OrderStatus status) {
    if (orders.containsKey(orderId)) {
      throw new IllegalArgumentException("Order already exists: " + orderId);
    }
    orders.put(orderId, new Order(customerId, quantity, amount, status));
  }

  private Order requireOrder(String orderId) {
    Order order = orders.get(orderId);
    if (order == null) {
      throw new IllegalArgumentException("Order not found: " + orderId);
    }
    return order;
  }

  // 許可するまでの管理をここが一括で担う
  private static void requireTransition(String orderId, OrderStatus current, OrderStatus target) {
    boolean allowed = switch (current) {
      case DRAFT -> target == OrderStatus.PLACED;
      case PLACED -> target == OrderStatus.CANCELLED;
      case CANCELLED -> false;
    };
    if (!allowed) {
      throw new IllegalStateException(
          "Invalid transition for order %s: %s -> %s".formatted(orderId, current, target));
    }
  }

  // copyOfでスナップショットを撮りループさせる
  private void notifyObservers(OrderEvent event) {
    for (OrderObserver observer : List.copyOf(obserbers)) {
      observer.onEvent(event);
    }
  }
}