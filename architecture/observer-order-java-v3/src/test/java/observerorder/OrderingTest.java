package observerorder;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.notification.OrderRecorder;
import observerorder.notification.PointService;
import observerorder.order.OrderEvent;
import observerorder.order.OrderService;

/**
 * OrderingTest
 */
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class OrderingTest {

  private static final int ORDER_COUNT = 5_000;
  private static final int WORKERS = 4;
  private static final int POINTS_PER_ORDER = 10;

  private record Result(int inconsistencies, int historySize, int pointsLeft) {
  }

  private static Result runScenario(DeliveryMode mode) {
    OrderService orderService = new OrderService();
    OrderRecorder recorder = new OrderRecorder();
    PointService pointService = new PointService();

    try (EventBus bus = new EventBus(mode, WORKERS)) {
      bus.subscribe(OrderEvent.class, event -> LockSupport.parkNanos(50_000));
      recorder.subscribeTo(bus);
      pointService.subscribeTo(bus);
      orderService.observerRegister(bus);

      for (int i = 0; i < ORDER_COUNT; i++) {
        String orderId = "ORD-" + i;
        String customerId = "customer-" + (i % 10);
        orderService.placeOrder(orderId, customerId, 1000);
        orderService.cancelOrder(orderId);
      }
    }
    return new Result(
        pointService.incoinsistencies().size(),
        recorder.eventHistory().size(),
        pointService.totalPoints());
  }

  @Test
  void singleQueueKeepsArrivalOrder() {
    Result result = runScenario(DeliveryMode.SINGLE_QUEUE);

    assertEquals(0, result.inconsistencies());
    assertEquals(0, result.pointsLeft());
    assertEquals(2 * ORDER_COUNT, result.historySize());
  }

  @Test
  void partitionedKeepsOrderPerOrderId() {
    Result result = runScenario(DeliveryMode.PARTITIONED);

    assertEquals(0, result.inconsistencies());
    assertEquals(0, result.pointsLeft());
    assertEquals(2 * ORDER_COUNT, result.historySize());
  }

  @Test
  void unorderedMayBreakOrderButLosesNothing() {
    Result result = runScenario(DeliveryMode.UNORDRED);

    System.out.printf("[UNORDERED] inconsistencies=%d, points left=%d (of %d orders)%n",
        result.inconsistencies(), result.pointsLeft(), ORDER_COUNT);
    assertEquals(2 * ORDER_COUNT, result.historySize());
    assertEquals(result.inconsistencies() * POINTS_PER_ORDER, result.pointsLeft());
  }
}