package observerorder.order;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * OrderService
 */
public class OrderService {

  private record Order(String customerId, int amount, boolean cancelled) {
  }

  private final CopyOnWriteArrayList<OrderObserver> observers = new CopyOnWriteArrayList<>();
  private final ConcurrentHashMap<String, Order> orders = new ConcurrentHashMap<>();

  public void register(OrderObserver observer) {
    Objects.requireNonNull(observer, "observer must not be null");
    observers.addIfAbsent(observer);
  }

  public void unregister(OrderObserver observer) {
    observers.remove(observer);
  }

  public void placeOrder(String orderId, String customerId, int amount) {
    OrderPlaced event = new OrderPlaced(orderId, customerId, amount);

    Order previous = orders.putIfAbsent(customerId, new Order(customerId, amount, false));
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

  private void notifyObservers(OrderEvent event) {
    for (OrderObserver observer : observers) {
      observer.onEvent(event);
    }
  }
}