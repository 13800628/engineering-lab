package observerorder.exploratory;

import static observerorder.exploratory.Support.observe;
import static observerorder.exploratory.Support.placed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.bus.HandlerFailure;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@Tag("exploratory")
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class ShutdowmExploratoryTest {

  private static final int EVENT_CAP = 200_000;

  @ParameterizedTest
  @EnumSource(DeliveryMode.class)
  void everyAcceptedEventIsProcessedEvenWhenPublishersRaceWithClose(DeliveryMode mode) throws Exception {
    int publisherCount = 4;
    EventBus bus = new EventBus(mode, 4);
    AtomicInteger accepted = new AtomicInteger();
    AtomicInteger rejectedPublishers = new AtomicInteger();
    AtomicInteger processed = new AtomicInteger();
    bus.subscribe(OrderEvent.class, event -> processed.incrementAndGet());

    List<Thread> publishers = new ArrayList<>();
    for (int p = 0; p < publisherCount; p++) {
      int publisherIndex = p;
      Thread publisher = new Thread(() -> {
        int sequence = 0;
        // 上限(EVENT_CAP)は、close が間に合わなくても暴走しないための安全装置。
        while (accepted.get() < EVENT_CAP) {
          try {
            bus.onEvent(placed("ORD-" + publisherIndex + "-" + sequence++));
            accepted.incrementAndGet();
          } catch (IllegalStateException closed) {
            rejectedPublishers.incrementAndGet();
            return; // 拒否されたら、そのスレッドは終わる
          }
        }
      }, "publisher-" + p);
      publisher.setDaemon(true);
      publishers.add(publisher);
      publisher.start();
    }

    while (accepted.get() < 2000) {
      Thread.onSpinWait();
    }
    bus.close();

    for (Thread publisher : publishers) {
      publisher.join(10_000);
      assertFalse(publisher.isAlive(), publisher.getName() + " did not stop");
    }

    observe("[%s] accepted=%d, processed=%d, publishers rejected=%d",
        mode, accepted.get(), processed.get(), rejectedPublishers.get());
    assertEquals(accepted.get(), processed.get());
  }

  @Test
  void eventPublishedByAHandlerWhileClosingIsRejectedAndRecordedAsFailure() throws Exception {
    EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1);
    CountDownLatch triggerStarted = new CountDownLatch(1);
    CountDownLatch closeHasBegun = new CountDownLatch(1);
    AtomicInteger followUpProcessed = new AtomicInteger();

    bus.subscribe(OrderEvent.class, event -> {
      switch (event.orderId()) {
        case "trigger" -> {
          triggerStarted.countDown();
          Support.await(closeHasBegun);
          bus.onEvent(new OrderPlaced("follow-up", "alice", 1000));
        }
        case "follow-up" -> followUpProcessed.incrementAndGet();
        default -> {
          // 何もしない
        }
      }
    });

    bus.onEvent(placed("trigger"));
    Support.await(triggerStarted);

    Thread closer = new Thread(bus::close, "closer");
    closer.start();

    while (true) {
      try {
        bus.onEvent(placed("probe"));
      } catch (IllegalStateException closed) {
        break;
      }
      LockSupport.parkNanos(100_000);
    }

    closeHasBegun.countDown();
    closer.join(15_000);
    assertFalse(closer.isAlive(), "close() should return after the queue is brained");

    List<HandlerFailure> failures = bus.failures();
    observe("follow-up processed=%d (lost), failures=%d, cause=%s",
        followUpProcessed.get(), failures.size(),
        failures.isEmpty() ? "-" : failures.get(0).cause().getMessage());

    assertEquals(0, followUpProcessed.get());
    assertEquals(1, failures.size());
    assertInstanceOf(IllegalStateException.class, failures.get(0).cause());
  }

  @Test
  @Timeout(value = 90, unit = TimeUnit.SECONDS)
  void closeCalledFromInsideAHandlerOnlyEndsWhenTheCloseTimeoutExpires() {
    EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1);
    bus.subscribe(OrderEvent.class, event -> bus.close());

    try {
      long start = System.nanoTime();
      bus.onEvent(placed("ORD-1"));

      long deadline = start + TimeUnit.SECONDS.toNanos(70);
      while (bus.failures().isEmpty() && System.nanoTime() < deadline) {
        LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(100));
      }
      long elapsedSeconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start);

      List<HandlerFailure> failures = bus.failures();
      observe("failure appeared after ~%d seconds: %s", elapsedSeconds,
          failures.isEmpty() ? "(none)" : failures.get(0).cause().getMessage());

      assertFalse(failures.isEmpty(), "close() inside a handler never returned");
      assertTrue(elapsedSeconds >= 25, "expected to wait for the 30 second close timeout");
    } finally {
      bus.close();
    }
  }
}
