package observerorder.exploratory;

import static observerorder.exploratory.Support.observe;
import static observerorder.exploratory.Support.placed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.order.OrderEvent;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Tag("exploratory")
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class PartitionExploratoryTest {

  private static final int WORKERS = 4;

  private static int partitionOf(String orderId) {
    return Math.floorMod(orderId.hashCode(), WORKERS);
  }

  private static String findOrderId(int partition, boolean samePartition, String prefix) {
    for (int i = 0;; i++) {
      String candidate = prefix + i;
      if ((partitionOf(candidate) == partition) == samePartition) {
        return candidate;
      }
    }
  }

  @Test
  void slowHandlerBlocksOnlyItsOwnPartition() throws Exception {
    String slowId = "slow-order";
    int slowPartition = partitionOf(slowId);
    String mateId = findOrderId(slowPartition, true, "mate-");
    String otherId = findOrderId(slowPartition, false, "other-");

    EventBus bus = new EventBus(DeliveryMode.PARTITIONED, WORKERS);
    CountDownLatch slowStarted = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    CountDownLatch mateDone = new CountDownLatch(1);
    CountDownLatch otherDone = new CountDownLatch(1);

    bus.subscribe(OrderEvent.class, event -> {
      if (event.orderId().equals(slowId)) {
        slowStarted.countDown();
        Support.await(release); // 遅い処理のふり
      } else if (event.orderId().equals(mateId)) {
        mateDone.countDown();
      } else if (event.orderId().equals(otherId)) {
        otherDone.countDown();
      }
    });

    try {
      bus.onEvent(placed(slowId));
      Support.await(slowStarted);
      bus.onEvent(placed(mateId));
      bus.onEvent(placed(otherId));

      boolean otherProgressed = otherDone.await(5, TimeUnit.SECONDS);
      boolean mateProgressed = mateDone.await(300, TimeUnit.MILLISECONDS);
      observe("partition of slow=%d, mate=%d, other=%d; "
          + "other progressed=%b, mate progressed while blocked=%b",
          slowPartition, partitionOf(mateId), partitionOf(otherId),
          otherProgressed, mateProgressed);

      assertTrue(otherProgressed, "another partition should not be blocked");
      assertFalse(mateProgressed, "the same partition should be blocked behind the slow one");

      release.countDown();
      assertTrue(mateDone.await(5, TimeUnit.SECONDS), "the mate should run after release");
    } finally {
      release.countDown(); // 失敗しても、ワーカーを止めたままにしない
      bus.close();
    }
  }

  @Test
  void sameOrderIdUsesOnlyOneWorker() {
    EventBus bus = new EventBus(DeliveryMode.PARTITIONED, WORKERS);
    Set<String> workerNames = ConcurrentHashMap.newKeySet();
    bus.subscribe(OrderEvent.class, event -> workerNames.add(Thread.currentThread().getName()));

    try (bus) {
      for (int i = 0; i < 1000; i++) {
        bus.onEvent(placed("HOT-ORDER"));
      }
    }

    observe("workers userd by 1000 event of the same orderId: %s", workerNames);
    assertEquals(1, workerNames.size());
  }

  @Test
  void differentOrderIdsWithTheSameHashCodeShareAWorker() {
    // "Aa" と "BB" は、hashCode がどちらも 2112 になる有名な組。
    assertEquals("Aa".hashCode(), "BB".hashCode());

    EventBus bus = new EventBus(DeliveryMode.PARTITIONED, WORKERS);
    Map<String, String> workerByOrder = new ConcurrentHashMap<>();
    bus.subscribe(OrderEvent.class,
        event -> workerByOrder.put(event.orderId(), Thread.currentThread().getName()));

    try (bus) {
      bus.onEvent(placed("Aa"));
      bus.onEvent(placed("BB"));
    }

    observe("Aa -> %s, BB -> %s", workerByOrder.get("Aa"), workerByOrder.get("BB"));
    assertEquals(workerByOrder.get("Aa"), workerByOrder.get("BB"));
  }

  /**
   * 【不変条件】hashCode が負や Integer.MIN_VALUE でも、振り分けで例外にならない。
   * 振り分けを Math.abs(hashCode) % size にすると、MIN_VALUE で
   * abs が負のまま(MIN_VALUE の絶対値は int に収まらない)になり、
   * 負の添字で IndexOutOfBoundsException になる。floorMod にしているのは、このため。
   */
  @Test
  void extremeHashCodesAreRoutedWithoutErrors() {
    List<String> orderIds = new ArrayList<>();
    // hashCode が Integer.MIN_VALUE になる、有名な文字列。違っていれば、使わない。
    if ("polygenelubricants".hashCode() == Integer.MIN_VALUE) {
      orderIds.add("polygenelubricants");
    } else {
      observe("polygenelubricants does not hash to Integer.MIN_VALUE on this JDK");
    }
    // 負の hashCode を持つ文字列を、いくつか探す。
    for (int i = 0; orderIds.size() < 6; i++) {
      String candidate = "ORD-" + i;
      if (candidate.hashCode() < 0) {
        orderIds.add(candidate);
      }
    }

    EventBus bus = new EventBus(DeliveryMode.PARTITIONED, WORKERS);
    Map<String, String> workerByOrder = new ConcurrentHashMap<>();
    bus.subscribe(OrderEvent.class,
        event -> workerByOrder.put(event.orderId(), Thread.currentThread().getName()));

    try (bus) {
      for (String orderId : orderIds) {
        bus.onEvent(placed(orderId)); // 振り分けで例外が出れば、ここで落ちる
      }
    }

    observe("routed: %s", workerByOrder);
    assertEquals(orderIds.size(), workerByOrder.size());
    workerByOrder.values().forEach(name -> assertTrue(name.startsWith("bus-partition-")));
  }

}
