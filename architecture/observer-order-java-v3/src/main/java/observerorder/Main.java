package observerorder;

import java.util.concurrent.locks.LockSupport;

import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.notification.OrderRecorder;
import observerorder.notification.PointService;
import observerorder.order.OrderEvent;
import observerorder.order.OrderService;

/**
 * Main
 */
public class Main {

  private static final int ORDER_COUNT = 5_000;
  private static final int WORKER_COUNT = 4;
  private static final int CUSTOMER_COUNT = 10;
  private static final long SIMULATED_WORK_NANOS = 100_000;

  private record Result(int incoinsistencies, int pointsLeft, int recorded, long elapsedMills) {
  }

  public static void main(String[] args) {
    run(DeliveryMode.PARTITIONED, 500);

    System.out.printf("orders=%d (each: place -> cancel), workers=%d, simulated work=%d us/event%n",
        ORDER_COUNT, WORKER_COUNT, SIMULATED_WORK_NANOS / 1000);
    System.out.printf("%-13s %15s %12s %9s %12s%n",
        "mode", "inconsistencies", "points left", "recorded", "elapsed(ms)");
    for (DeliveryMode mode : DeliveryMode.values()) {
      Result result = run(mode, ORDER_COUNT);
      System.out.printf("%-13s %15d %12d %9d %12d%n",
          mode, result.incoinsistencies(), result.pointsLeft(),
          result.recorded(), result.elapsedMills());
    }

    System.out.println();
    System.out.println("expected: points left = 0 (every order was placed, then cancelled).");
    System.out.println("recorded = 2 x orders in every mode: ordering breaks, but no event is lost.");
  }

  private static Result run(DeliveryMode mode, int orderCount) {
    OrderService orderService = new OrderService();
    OrderRecorder recorder = new OrderRecorder();
    PointService pointService = new PointService();

    long start = System.nanoTime();

    try (EventBus bus = new EventBus(mode, WORKER_COUNT)) {
      bus.subscribe(OrderEvent.class, event -> LockSupport.parkNanos(SIMULATED_WORK_NANOS));
      recorder.subscribeTo(bus);
      pointService.subscribeTo(bus);
      orderService.observerRegister(bus);

      for (int i = 0; i < orderCount; i++) {
        String orderId = "order-" + i;
        String customerId = "customer-" + (i % CUSTOMER_COUNT);
        orderService.placeOrder(orderId, customerId, 1000);
        orderService.cancelOrder(orderId);
      }
    }

    long elapsedMills = (System.nanoTime() - start) / 1_000_000;
    return new Result(pointService.incoinsistencies().size(), pointService.totalPoints(),
        recorder.eventHistory().size(),
        elapsedMills);
  }
}