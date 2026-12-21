package observerorder.order;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * OrderService
 */
public class OrderService {

  // 不変にして状態を変化させるときは新しいインスタンスに差し替える
  // 本来であれば柔軟性を持たせるために書き換え、それに伴う他スレッドから見られないようにする処理などが必要か
  private record Order(String customerId, int amount, boolean cancelled) {
  }

  // 前回スナップショットを自作していたものを今回はCopyOnWriteArrayListに肩代わりしてもらう(今回で初めて出会ったものなので便利そうなら活用)
  private final CopyOnWriteArrayList<OrderObserver> observers = new CopyOnWriteArrayList<>();

  // ConcurrentHashMap は、内部を細かく分けて部分的にロックするのでデータ処理が多いものには良いか
  private final ConcurrentHashMap<String, Order> orders = new ConcurrentHashMap<>();

  // observerの登録
  // 二重重複は無視
  public void observerRegister(OrderObserver observer) {
    Objects.requireNonNull(observer, "observer must not be null");
    observers.addIfAbsent(observer);
  }

  public void unregister(OrderObserver observer) {
    observers.remove(observer);
  }

  // IDを元に二重しているかの判断を行う、別スレッドでの呼んでも成功は一つ
  // ログやレスポンスでの失敗をエラーとして返す仕様だとこれでは調査しにくくなる
  public void placeOrder(String orderId, String customerId, int amount) {
    OrderPlaced event = new OrderPlaced(orderId, customerId, amount);

    Order previous = orders.putIfAbsent(orderId, new Order(customerId, amount, false));
    if (previous != null) {
      throw new IllegalArgumentException("Order already exists: " + orderId);
    }
    notifyObservers(event);
  }

  public void cancelOrder(String orderId) {
    if (orderId == null || orderId.isBlank()) {
      throw new IllegalArgumentException("orderId must not be blank");
    }

    Order cancelled = orders.compute(orderId, (id, current) -> {
      if (current == null) {
        throw new IllegalArgumentException("Order not found: " + id);
      }
      if (current.cancelled()) {
        throw new IllegalStateException("Order already cancelled: " + id);
      }
      return new Order(current.customerId(), current.amount(), true);
    });
    notifyObservers(new OrderCancelled(orderId, cancelled.customerId(), cancelled.amount()));
  }

  // 全Observerにイベントを渡す
  /**
   * 状態の更新と通知は別々に
   * 注文を作ったスレッドが同じスレッドで続けてキャンセルする使い方
   */
  private void notifyObservers(OrderEvent event) {
    for (OrderObserver observer : observers) {
      observer.onEvent(event);
    }
  }
}