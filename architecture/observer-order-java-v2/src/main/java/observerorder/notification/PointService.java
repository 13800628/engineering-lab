package observerorder.notification;

import java.util.HashMap;
import java.util.Map;

import observerorder.bus.EventBus;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderPlaced;

/**
 * PointService
 */
public class PointService {

  private static final int YEN_PER_POINT = 100;

  private final Map<String, Integer> pointsByCostomer = new HashMap<>();

  public void subscribeTo(EventBus bus) {
    bus.subscribe(OrderPlaced.class, this::onOrderPlaced);
    bus.subscribe(OrderCancelled.class, this::onOrderCancelled);
  }

  private void onOrderPlaced(OrderPlaced event) {
    addPoints(event.customerId(), event.amount() / YEN_PER_POINT);
  }

  private void onOrderCancelled(OrderCancelled event) {
    addPoints(event.customerId(), -(event.amount() / YEN_PER_POINT));
  }

  public int pointsOf(String customerId) {
    return pointsByCostomer.getOrDefault(customerId, 0);
  }

  public void addPoints(String customerId, int delta) {
    int total = pointsByCostomer.merge(customerId, delta, Integer::sum);
    System.out.printf("[PointService] %s %+d (total %d)%n", customerId, delta, total);
  }
}