package observerorder.exploratory;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import observerorder.order.OrderCancelled;
import observerorder.order.OrderPlaced;

final class Support {

  private Support() {
  }

  static OrderPlaced placed(String orderId) {
    return new OrderPlaced(orderId, "alice", 1000);
  }

  static OrderCancelled cancelled(String orderId) {
    return new OrderCancelled(orderId, "alice", 1000);
  }

  static void await(CountDownLatch latch) {
    try {
      if (!latch.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("latch was not released within 10 seconds");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupred while waithing", e);
    }
  }

  static void observe(String format, Object... args) {
    System.out.printf("[observe] " + format + "%n", args);
  }
}
