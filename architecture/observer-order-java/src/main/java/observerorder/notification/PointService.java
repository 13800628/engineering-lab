package observerorder.notification;

import java.util.HashMap;
import java.util.Map;

import observerorder.monitor.OrderEventHandler;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;

public class PointService implements OrderEventHandler {
  private static final int YEN_PER_POINT = 100;
  private final Map<String, Integer> pointsByCustomer = new HashMap<>();

  @Override
  public void handle(OrderEvent event) {
    switch (event) {
      case OrderPlaced placed ->
        addPoints(placed.customerId(), placed.amount() / YEN_PER_POINT);
      case OrderCancelled cancelled ->
        addPoints(cancelled.customerId(), -(cancelled.amount() / YEN_PER_POINT));
    }
  }

  public int pointsOf(String customerId) {
    return pointsByCustomer.getOrDefault(customerId, 0);
  }

  private void addPoints(String customerId, int delta) {
    int total = pointsByCustomer.merge(customerId, delta, Integer::sum);
    System.out.printf("[PointService] %s %+d (total %d)%n", customerId, delta, total);
  }
}
