package observerorder.exploratory;

import static observerorder.exploratory.Support.observe;
import static observerorder.exploratory.Support.placed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.bus.HandlerFailure;
import observerorder.order.OrderEvent;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Tag("exploratory")
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class HandlerFailureExploratoryTest {

  @Test
  void failuresFromManyWorkersAreAllRecordedWithTheirOwnEvent() {
    int eventCount = 2000;
    EventBus bus = new EventBus(DeliveryMode.PARTITIONED, 4);
    bus.subscribe(OrderEvent.class, event -> {
      throw new IllegalStateException("failed: " + event.orderId());
    });

    try (bus) {
      for (int i = 0; i < eventCount; i++) {
        bus.onEvent(placed("ORD-" + i));
      }
    }

    List<HandlerFailure> failures = bus.failures();
    Set<String> workerNames = ConcurrentHashMap.newKeySet();
    for (HandlerFailure failure : failures) {
      workerNames.add(failure.threadName());
      assertEquals("failed: " + failure.event().orderId(), failure.cause().getMessage());
    }

    observe("failures=%d (expected %d), recorded on workers=%s",
        failures.size(), eventCount, workerNames);
    assertEquals(eventCount, failures.size());
    assertTrue(workerNames.size() <= 4);
  }

  @Test
  void errorThrownByAHandlerEscapesTheIsolationButTheBusKeepsWorking() {
    EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1);
    Set<String> workerNames = ConcurrentHashMap.newKeySet();
    Queue<String> reachedSecondHandler = new ConcurrentLinkedQueue<>();

    bus.subscribe(OrderEvent.class, event -> {
      workerNames.add(Thread.currentThread().getName());
      if (event.orderId().equals("error")) {
        throw new AssertionError("simulated Error");
      }
    });
    bus.subscribe(OrderEvent.class, event -> reachedSecondHandler.add(event.orderId()));

    try (bus) {
      bus.onEvent(placed("before"));
      bus.onEvent(placed("error"));
      bus.onEvent(placed("after"));
    }

    observe("recorded failures=%d (Error is not recorded)", bus.failures().size());
    observe("workers seen=%s (a second name means the worker was replaced)", workerNames);
    observe("second handler received=%s", List.copyOf(reachedSecondHandler));

    assertTrue(reachedSecondHandler.contains("before"));
    assertTrue(reachedSecondHandler.contains("after"), "a replacement worker should continue");
    assertFalse(reachedSecondHandler.contains("error"),
        "the second handler is skipped for the event whose first handler threw an Error");
  }

}
