package observerorder.notification;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

import observerorder.bus.EventBus;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderPlaced;

/**
 * PointService
 */
public class PointService {

  private static final int YEN_PER_POINT = 100;
  private final Map<String, Integer> pointByCustomer = new ConcurrentHashMap<>();
  private final Set<String> placedOrderIds = ConcurrentHashMap.newKeySet();
  private final Queue<String> inconsistencies = new ConcurrentLinkedDeque<>();

  public void subscribeTo(EventBus bus) {
    bus.subscribe(OrderPlaced.class, this::onOrderPlaced);
    bus.subscribe(OrderCancelled.class, this::onOrderCancelled);
  }

  private void onOrderPlaced(OrderPlaced event) {
    placedOrderIds.add(event.orderId());
    addPoints(event.customerId(), event.amount() / YEN_PER_POINT);
  }

  private void onOrderCancelled(OrderCancelled event) {
    if (!placedOrderIds.contains(event.orderId())) {
      inconsistencies.add("OrderCancelled processed before OrderPlaced: " + event.orderId());
      return;
    }
    addPoints(event.customerId(), -(event.amount() / YEN_PER_POINT));
  }

  private void addPoints(String customerId, int delta) {
    pointByCustomer.merge(customerId, delta, Integer::sum);
  }

  public int pointOf(String customerId) {
    return pointByCustomer.getOrDefault(customerId, 0);
  }

  public int totalPoints() {
    return pointByCustomer.values().stream().mapToInt(Integer::intValue).sum();
  }

  public List<String> incoinsistencies() {
    return List.copyOf(inconsistencies);
  }
}