package observerorder.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderService;

/**
 * PointServiceTest
 */
@Timeout(value = 30, unit = TimeUnit.SECONDS)
class PointServiceTest {

  @Test
  void pointsAreAddedOnPlaceAndSubtractedOnCancel() {
    OrderService orderService = new OrderService();
    PointService pointService = new PointService();
    try (EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1)) {
      pointService.subscribeTo(bus);
      orderService.register(bus);

      orderService.placeOrder("ORD-1", "alice", 5000);
      orderService.placeOrder("ORD-2", "alice", 3000);
      orderService.cancelOrder("ORD-1");
    }

    assertEquals(30, pointService.pointOf("alice"));
    assertEquals(0, pointService.incoinsistencies().size());
  }

  @Test
  void cancelWithoutPlaceIsRecordedAsInconsistencyAndNotSubtracted() {
    PointService pointService = new PointService();
    try (EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1)) {
      pointService.subscribeTo(bus);
      bus.onEvent(new OrderCancelled("ORD-X", "alice", 1000));
    }

    assertEquals(1, pointService.incoinsistencies().size());
    assertEquals(
        "OrderCancelled processed before OrderPlaced: ORD-X",
        pointService.incoinsistencies().get(0));
    assertEquals(0, pointService.pointOf("alice"));
  }

  @Test
  void pointsFromParallelWorkersAreNotLost() {
    int orderCount = 2000;
    OrderService orderService = new OrderService();
    PointService pointService = new PointService();
    try (EventBus bus = new EventBus(DeliveryMode.PARTITIONED, 4)) {
      pointService.subscribeTo(bus);
      orderService.register(bus);

      for (int i = 0; i < orderCount; i++) {
        orderService.placeOrder("ORD-" + i, "alice", 100);
      }
    }

    assertEquals(orderCount, pointService.pointOf("alice"));
  }
}
