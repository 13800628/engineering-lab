package observerorder.order;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 注文処理一覧を行い、Observerに知らせる
 * 各種処理は実装していたmonitor, notificationの要素を入れずに疎結合を実現させる
 */

public class OrderService {
  // 登録順に通知する
  private final List<OrderObserver> observers = new ArrayList<>();

  // 確定済みの注文(キャセル処理で使うために一時的に持たせるもの)
  // ここの圧迫が場合によっては問題になる可能性があるので持ち方は検討することも必要か
  private final Map<String, OrderPlaced> activeOrders = new HashMap<>();

  // Observersに登録するためのもの
  public void register(OrderObserver observer) {
    Objects.requireNonNull(observer, "observer must not be null");
    // 二重登録は同じイベント通知を行なってしまうので防ぐ(その他の防ぐべきシチュエーションありか)
    if (!observers.contains(observer)) {
      observers.add(observer);
    }
  }

  // 登録の解除
  public void unregister(OrderObserver observer) {
    observers.remove(observer);
  }

  // 注文を確定し、通知をOrderPlacedの形で発行する
  public void placeOrder(String orderId, String customerId, int quantity, int amount) {
    OrderPlaced event = new OrderPlaced(orderId, customerId, quantity, amount);

    if (activeOrders.containsKey(orderId)) {
      throw new IllegalArgumentException("Order already exists: " + orderId);
    }
    activeOrders.put(orderId, event);
    notifyObservers(event);
  }

  // 注文をキャンセルし、OrderCancelledを発行する
  public void cancelOrder(String orderId) {
    OrderPlaced placed = activeOrders.remove(orderId);
    if (placed == null) {
      throw new IllegalArgumentException("Order not found: " + orderId);
    }
    notifyObservers(new OrderCancelled(orderId, placed.customerId(), placed.amount()));
  }

  // 全Observerにイベントを登録順に渡す
  // 通知する側も通知を受け取る側もこれ以上は情報を受け取らないことを条件としてコピーとしてスナップpショットをとりそのデータを通知として発行する
  // システムとしては処理は不完全でより精密なロック、解放などのロジックが必要だが今回は簡易的に実装する
  private void notifyObservers(OrderEvent event) {
    for (OrderObserver observer : List.copyOf(observers)) {
      observer.onEvent(event);
    }
  }
}
