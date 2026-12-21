package observerorder.exploratory;

import static observerorder.exploratory.Support.cancelled;
import static observerorder.exploratory.Support.observe;
import static observerorder.exploratory.Support.placed;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.notification.OrderRecorder;
import observerorder.notification.PointService;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;
import observerorder.order.OrderService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * 想定外のデータを流したとき、各部品はどうなるか。
 * 多くは「現状の記録」: OrderService を通さず、バスに直接イベントを流して、
 * 購読者が「上流が正しいイベントを流す」ことをどれだけ前提にしているかを観察する。
 */
@Tag("exploratory")
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class UnexpectedDataExploratoryTest {

  /** 1本のワーカー(SINGLE_QUEUE)に流し、close 後の PointService を返す。順序は常に到着順。 */
  private static PointService feed(Consumer<EventBus> publisher) {
    PointService pointService = new PointService();
    try (EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1)) {
      pointService.subscribeTo(bus);
      publisher.accept(bus);
    }
    return pointService;
  }

  /** 【現状の記録】null は、呼び出し元のスレッドですぐ拒否される。バスは壊れない。 */
  @Test
  void nullInputsAreRejectedOnTheCallerThreadAndTheBusKeepsWorking() {
    AtomicInteger processed = new AtomicInteger();
    EventBus bus = new EventBus(DeliveryMode.SINGLE_QUEUE, 1);
    bus.subscribe(OrderEvent.class, event -> processed.incrementAndGet());

    try (bus) {
      assertThrows(NullPointerException.class, () -> bus.onEvent(null));
      assertThrows(NullPointerException.class, () -> bus.subscribe(null, event -> {
      }));
      assertThrows(NullPointerException.class, () -> bus.subscribe(OrderEvent.class, null));

      assertDoesNotThrow(() -> bus.onEvent(placed("ORD-1")));
    }

    // 非同期でも、null の拒否はワーカーに渡る前(呼び出し元のスレッド)で起きる。
    // 失敗が failures() に溜まるのではなく、呼び出し元に例外として届く。
    assertEquals(1, processed.get());
    assertEquals(0, bus.failures().size());
  }

  /**
   * 【現状の記録】同じイベントが2回届くと、ポイントは2回加算される(冪等でない)。
   * OrderService は二重確定を防ぐが、バスに直接流せば素通りする。
   * 実務のメッセージングでは「少なくとも1回届く(重複しうる)」配送が普通で、
   * その場合、購読者の側で重複を弾く工夫(冪等性)が必要になる。
   */
  @Test
  void duplicateEventsAreAppliedTwice() {
    PointService pointService = feed(bus -> {
      bus.onEvent(placed("ORD-1"));
      bus.onEvent(placed("ORD-1"));
    });

    observe("points after the same OrderPlaced twice: %d (one order is worth 10)",
        pointService.pointOf("alice"));
    assertEquals(20, pointService.pointOf("alice"));
  }

  /**
   * 【現状の記録】確定の前にキャンセルが届くと、不整合として記録されるが、
   * 後から届いた確定でポイントが加算され、「キャンセルされた注文のポイント」が残る。
   * UNORDERED で順序が崩れたときに起きる実害を、順序を手で再現して確認している。
   */
  @Test
  void cancelBeforePlaceLeavesPhantomPoints() {
    PointService pointService = feed(bus -> {
      bus.onEvent(cancelled("ORD-1"));
      bus.onEvent(placed("ORD-1"));
    });

    observe("inconsistencies=%s, points=%d",
        pointService.incoinsistencies(), pointService.pointOf("alice"));
    assertEquals(1, pointService.incoinsistencies().size());
    assertEquals(10, pointService.pointOf("alice"));
  }

  /**
   * 【現状の記録】同じキャンセルが2回届くと、ポイントが二重に減り、マイナスになる。
   * PointService は「確定を見たことがあるか」しか見ておらず、
   * 「もうキャンセル済みか」は覚えていない。
   */
  @Test
  void cancelDeliveredTwiceMakesPointsNegative() {
    PointService pointService = feed(bus -> {
      bus.onEvent(placed("ORD-1"));
      bus.onEvent(cancelled("ORD-1"));
      bus.onEvent(cancelled("ORD-1"));
    });

    observe("points after place, cancel, cancel: %d", pointService.pointOf("alice"));
    assertEquals(-10, pointService.pointOf("alice"));
  }

  /**
   * 【現状の記録】金額が極端に大きいと、ポイントの合計が int の範囲を超え、
   * 例外なく、静かに桁あふれ(オーバーフロー)してマイナスになる。
   * 期待値は、long で計算した本来の合計を int に切り詰めたもの。
   */
  @Test
  void pointTotalOverflowsSilently() {
    int orderCount = 150;
    int pointsPerOrder = Integer.MAX_VALUE / 100; // 21,474,836

    PointService pointService = feed(bus -> {
      for (int i = 0; i < orderCount; i++) {
        bus.onEvent(new OrderPlaced("ORD-" + i, "alice", Integer.MAX_VALUE));
      }
    });

    long trueTotal = (long) orderCount * pointsPerOrder;
    int expectedAfterWrap = (int) trueTotal;
    observe("true total=%d, stored=%d (wrapped around)", trueTotal, pointService.pointOf("alice"));
    assertEquals(expectedAfterWrap, pointService.pointOf("alice"));
  }

  /**
   * 【不変条件】変わった注文ID(日本語、サロゲートペアの絵文字、先頭の空白、改行、
   * 約100万文字)でも、注文 → キャンセルが正しく処理される。
   * orderId の検証は「空白だけでない」ことだけなので、これらは通る。
   */
  @Test
  void unusualOrderIdsAreHandledLikeAnyOther() {
    List<String> orderIds = List.of(
        "注文-1",
        "\uD83C\uDF89-order", // 絵文字(サロゲートペア)
        " leading-space",
        "with\nnewline",
        "a".repeat(1_000_000));

    OrderService orderService = new OrderService();
    OrderRecorder recorder = new OrderRecorder();
    PointService pointService = new PointService();
    try (EventBus bus = new EventBus(DeliveryMode.PARTITIONED, 4)) {
      recorder.subscribeTo(bus);
      pointService.subscribeTo(bus);
      orderService.observerRegister(bus);

      for (String orderId : orderIds) {
        orderService.placeOrder(orderId, "alice", 1000);
        orderService.cancelOrder(orderId);
      }
    }

    assertEquals(2 * orderIds.size(), recorder.eventHistory().size());
    assertEquals(0, pointService.incoinsistencies().size());
    assertEquals(0, pointService.pointOf("alice"));
  }
}