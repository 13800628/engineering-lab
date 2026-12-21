package observerorder.order;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 60, unit = TimeUnit.SECONDS)
class OrderServiceTest {

  private static final int ROUNDS = 500;
  private static final int THREADS = 8;

  private OrderService orderService;
  private List<OrderEvent> received;

  @BeforeEach
  void setUp() {
    orderService = new OrderService();
    received = new ArrayList<>();
    orderService.observerRegister(received::add);
  }

  @Test
  void placeAndCancelPublishEvents() {
    orderService.placeOrder("ORD-1", "alice", 1000);
    orderService.cancelOrder("ORD-1");

    assertEquals(
        List.of(new OrderPlaced("ORD-1", "alice", 1000),
            new OrderCancelled("ORD-1", "alice", 1000)),
        received);
  }

  @Test
  void cancellingUnknownOrderFails() {
    assertThrows(IllegalArgumentException.class, () -> orderService.cancelOrder("NOPE"));
    assertEquals(List.of(), received);
  }

  @Test
  void cancellingTwiceFails() {
    orderService.placeOrder("ORD-1", "alice", 1000);
    orderService.cancelOrder("ORD-1");

    assertThrows(IllegalStateException.class, () -> orderService.cancelOrder("ORD-1"));
    assertEquals(2, received.size());
  }

  @Test
  void placingTwiceFails() {
    orderService.placeOrder("ORD-1", "alice", 1000);

    assertThrows(IllegalArgumentException.class,
        () -> orderService.placeOrder("ORD-1", "bob", 2000));
    assertEquals(1, received.size());
  }

  @Test
  void invalidValuesAreRejectedAndLeaveNoTraceOfTheOrder() {
    assertThrows(IllegalArgumentException.class,
        () -> orderService.placeOrder("ORD-1", "", 1000));
    assertThrows(IllegalArgumentException.class,
        () -> orderService.placeOrder("ORD-1", "alice", 0));

    assertDoesNotThrow(() -> orderService.placeOrder("ORD-1", "alice", 1000));
  }

  @Test
  void sameObserverRegisteredTwiceIsNotifiedOnce() {
    AtomicInteger calls = new AtomicInteger();
    OrderObserver observer = event -> calls.incrementAndGet();
    orderService.observerRegister(observer);
    orderService.observerRegister(observer);

    orderService.placeOrder("ORD-1", "alice", 1000);

    assertEquals(1, calls.get());
  }

  @Test
  void onlyOneOfConcurrentPlacesOfTheSameOrderSucceeds() throws Exception {
    AtomicInteger published = new AtomicInteger();
    OrderService service = new OrderService();
    service.observerRegister(event -> published.incrementAndGet());

    for (int round = 0; round < ROUNDS; round++) {
      String orderId = "ORD-" + round;
      int successes = runConcurrently(THREADS,
          index -> service.placeOrder(orderId, "alice", 1000));
      assertEquals(1, successes, "round " + round);
    }
    assertEquals(ROUNDS, published.get());
  }

  @Test
  void onlyOneOfConcurrentCancelsOfTheSameOrderSucceeds() throws Exception {
    AtomicInteger cancelledEvents = new AtomicInteger();
    OrderService service = new OrderService();
    service.observerRegister(event -> {
      if (event instanceof OrderCancelled) {
        cancelledEvents.incrementAndGet();
      }
    });

    for (int round = 0; round < ROUNDS; round++) {
      String orderId = "ORD-" + round;
      service.placeOrder(orderId, "alice", 1000);
      int successes = runConcurrently(THREADS, index -> service.cancelOrder(orderId));
      assertEquals(1, successes, "round " + round);
    }
    assertEquals(ROUNDS, cancelledEvents.get());
  }

  @Test
  void concurrentPlacesOfDifferentOrdersAllSucceed() throws Exception {
    AtomicInteger published = new AtomicInteger();
    OrderService service = new OrderService();
    service.observerRegister(event -> published.incrementAndGet());

    int ordersPerThread = 1000;
    int successes = runConcurrently(THREADS, index -> {
      for (int i = 0; i < ordersPerThread; i++) {
        service.placeOrder("ORD-" + index + "-" + i, "alice", 1000);
      }
    });

    assertEquals(THREADS, successes);
    assertEquals(THREADS * ordersPerThread, published.get());
  }

  private static int runConcurrently(int threads, IntConsumer action) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    try {
      CountDownLatch ready = new CountDownLatch(threads);
      CountDownLatch start = new CountDownLatch(1);
      AtomicInteger successes = new AtomicInteger();
      List<Future<?>> futures = new ArrayList<>();

      for (int i = 0; i < threads; i++) {
        int index = i;
        futures.add(pool.submit(() -> {
          ready.countDown();
          start.await();
          try {
            action.accept(index);
            successes.incrementAndGet();
          } catch (RuntimeException lostTheRace) {
          }
          return null;
        }));
      }

      ready.await();
      start.countDown();
      for (Future<?> future : futures) {
        future.get(10, TimeUnit.SECONDS);
      }
      return successes.get();
    } finally {
      pool.shutdownNow();
    }
  }
}