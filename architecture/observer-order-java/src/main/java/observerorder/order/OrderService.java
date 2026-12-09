package observerorder.order;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class OrderService {
  private final List<OrderObserver> observers = new ArrayList<>();
  private final Map<String, OrderPlaced> activeOrders = new HashMap<>();

  public void register(OrderObserver observer) {
    Objects.requireNonNull(observer, "observer must not be null");
    if (!observers.contains(observer)) {
      observers.add(observer);
    }
  }

  public void unregister(OrderObserver observer) {
    observers.remove(observer);
  }

  public void placeOrder(String orderId, String customerId, int quantity, int amount) {
    OrderPlaced event = new OrderPlaced(orderId, customerId, quantity, amount);

    if (activeOrders.containsKey(orderId)) {
      throw new IllegalArgumentException("Order already exists: " + orderId);
    }
    activeOrders.put(orderId, event);
    notifyObservers(event);
  }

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
