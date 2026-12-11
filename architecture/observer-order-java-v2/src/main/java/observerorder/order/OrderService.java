package observerorder.order;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class OrderService {

  // 登録順に通知するため、順序を保つ ArrayList を使う。
  private final List<OrderObserver> observers = new ArrayList<>();

  // 確定済み(まだキャンセルされていない)注文。
  // キャンセル時に「存在しない注文」を弾くのと、
  // OrderCancelled に顧客IDと金額を載せるために使う。
  private final Map<String, OrderPlaced> activeOrders = new HashMap<>();

  /** Observerを登録する。同じインスタンスの二重登録は無視する。 */
  public void register(OrderObserver observer) {
    Objects.requireNonNull(observer, "observer must not be null");
    // 二重登録を許すと、同じイベントが同じ相手に2回届いてしまう。
    if (!observers.contains(observer)) {
      observers.add(observer);
    }
  }

  /** Observerの登録を解除する。登録されていなければ何もしない。 */
  public void unregister(OrderObserver observer) {
    observers.remove(observer);
  }

  /** 注文を確定し、OrderPlaced を発行する。 */
  public void placeOrder(String orderId, String customerId, int quantity, int amount) {
    // 先にイベントを作る。不正な値ならここで例外になり、
    // 状態(activeOrders)も通知も一切変わらない。
    OrderPlaced event = new OrderPlaced(orderId, customerId, quantity, amount);

    if (activeOrders.containsKey(orderId)) {
      throw new IllegalArgumentException("Order already exists: " + orderId);
    }
    activeOrders.put(orderId, event);

    // 自分の状態を変え終わってから通知する。
    notifyObservers(event);
  }

  /** 注文をキャンセルし、OrderCancelled を発行する。存在しない注文はエラー。 */
  public void cancelOrder(String orderId) {
    OrderPlaced placed = activeOrders.remove(orderId);
    if (placed == null) {
      throw new IllegalArgumentException("Order not found: " + orderId);
    }
    notifyObservers(new OrderCancelled(orderId, placed.customerId(), placed.amount()));
  }

  private void notifyObservers(OrderEvent event) {
    for (OrderObserver observer : List.copyOf(observers)) {
      observer.onEvent(event);
    }
  }
}