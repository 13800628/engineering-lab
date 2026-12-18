package observerorder.bus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class EventBusTest {

  private final List<EventBus> createdBuses = new ArrayList<>();

  private EventBus newBus(DeliveryMode mode, int workers) {
    EventBus bus = new EventBus(mode, workers);
    createdBuses.add(bus);
    return bus;
  }

  @AfterEach
  void closeAllBuses() {
    createdBuses.forEach(EventBus::close);
  }

  private static OrderPlaced placed(String orderId) {
    return new OrderPlaced(orderId, "alice", 1000);
  }

  private static OrderCancelled cancelled(String orderId) {
    return new OrderCancelled(orderId, "alice", 1000);
  }

  @Test
  void handlersRunOnWorkerThreadNotOnCallerThread() {
    EventBus bus = newBus(DeliveryMode.SINGLE_QUEUE, 1);
    AtomicReference<String> handlerThread = new AtomicReference<>();
    bus.subscribe(OrderPlaced.class, event -> handlerThread.set(Thread.currentThread().getName()));

    bus.onEvent(placed("ORD-1"));
    bus.close();

    assertTrue(handlerThread.get().startsWith("bus-single"));
    assertFalse(handlerThread.get().equals(Thread.currentThread().getName()));
  }

  @Test
  void typedSubscriptionReceivesOnlyThatType() {
    EventBus bus = newBus(DeliveryMode.SINGLE_QUEUE, 1);
    Queue<OrderEvent> received = new ConcurrentLinkedQueue<>();
    bus.subscribe(OrderCancelled.class, received::add);

    bus.onEvent(placed("ORD-1"));
    bus.onEvent(cancelled("ORD-1"));
    bus.close();

    assertEquals(List.of(cancelled("ORD-1")), List.copyOf(received));
  }

  @Test
  void singleQueueProcessesEventsInArrivalOrder() {
    EventBus bus = newBus(DeliveryMode.SINGLE_QUEUE, 1);
    Queue<String> processed = new ConcurrentLinkedQueue<>();
    bus.subscribe(OrderPlaced.class, event -> processed.add(event.orderId()));

    List<String> expected = new ArrayList<>();
    for (int i = 0; i < 1000; i++) {
      String orderId = "ORD-" + i;
      expected.add(orderId);
      bus.onEvent(placed(orderId));
    }
    bus.close();

    assertEquals(expected, List.copyOf(processed));
  }

  @Test
  void sameOrderIdAlwaysGoesToTheSameWorker() {
    EventBus bus = newBus(DeliveryMode.PARTITIONED, 4);
    Map<String, Set<String>> threadsByOrder = new ConcurrentHashMap<>();
    bus.subscribe(OrderEvent.class, event -> threadsByOrder
        .computeIfAbsent(event.orderId(), key -> ConcurrentHashMap.newKeySet())
        .add(Thread.currentThread().getName()));

    for (int i = 0; i < 20; i++) {
      for (int order = 0; order < 50; order++) {
        String orderId = "ORD-" + order;
        bus.onEvent(i % 2 == 0 ? placed(orderId) : cancelled(orderId));
      }
    }
    bus.close();

    assertEquals(50, threadsByOrder.size());
    threadsByOrder
        .forEach((orderId, threads) -> assertEquals(1, threads.size(), orderId + " was handled by " + threads));
  }

  @Test
  void differentOrderIdsAreProcessedByMultipleWorkers() {
    EventBus bus = newBus(DeliveryMode.PARTITIONED, 4);
    Set<String> workerNames = ConcurrentHashMap.newKeySet();
    bus.subscribe(OrderEvent.class, event -> workerNames.add(Thread.currentThread().getName()));

    for (int i = 0; i < 200; i++) {
      bus.onEvent(placed("ORD-" + i));
    }
    bus.close();

    assertTrue(workerNames.size() > 1, "worker names: " + workerNames);
    assertTrue(workerNames.size() <= 4, "worker names: " + workerNames);
  }

  @Test
  void failingHandlerDoesNotStopOtherHandlersOrLaterEventsAndFailureIsRecorded() {
    EventBus bus = newBus(DeliveryMode.SINGLE_QUEUE, 1);
    Queue<String> processed = new ConcurrentLinkedQueue<>();
    bus.subscribe(OrderEvent.class, event -> {
      if (event.orderId().startsWith("bad")) {
        throw new IllegalStateException("boom " + event.orderId());
      }
    });
    bus.subscribe(OrderEvent.class, event -> processed.add(event.orderId()));

    bus.onEvent(placed("good-0"));
    bus.onEvent(placed("bad-0"));
    bus.onEvent(placed("good-1"));
    bus.onEvent(placed("bad-1"));
    bus.onEvent(placed("good-2"));
    bus.close();

    assertEquals(List.of("good-0", "bad-0", "good-1", "bad-1", "good-2"), List.copyOf(processed));
    List<HandlerFailure> failures = bus.failures();
    assertEquals(2, failures.size());
    assertEquals("boom bad-0", failures.get(0).cause().getMessage());
    assertEquals(placed("bad-0"), failures.get(0).event());
    assertTrue(failures.get(0).threadName().startsWith("bus-single"));
  }

  @Test
  void closeWaitsUntilAllQueuedEventsAreProcessed() {
    EventBus bus = newBus(DeliveryMode.SINGLE_QUEUE, 1);
    AtomicInteger processed = new AtomicInteger();
    bus.subscribe(OrderEvent.class, event -> {
      LockSupport.parkNanos(20_000);
      processed.incrementAndGet();
    });

    for (int i = 0; i < 1000; i++) {
      bus.onEvent(placed("ORD-" + i));
    }
    bus.close();
    assertEquals(1000, processed.get());
  }

  @Test
  void publishAfterCloseThrows() {
    for (DeliveryMode mode : DeliveryMode.values()) {
      EventBus bus = newBus(mode, 2);
      bus.close();

      assertThrows(IllegalStateException.class, () -> bus.onEvent(placed("ORD-1")),
          "mode: " + mode);
    }
  }

  @Test
  void closeCanBeCalledTwice() {
    EventBus bus = newBus(DeliveryMode.PARTITIONED, 2);
    bus.close();
    bus.close();
  }
}