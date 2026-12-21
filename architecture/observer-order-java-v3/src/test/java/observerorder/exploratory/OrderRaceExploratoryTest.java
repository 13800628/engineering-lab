package observerorder.exploratory;

import static observerorder.exploratory.Support.observe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.concurrent.TimeUnit;
import observerorder.bus.DeliveryMode;
import observerorder.bus.EventBus;
import observerorder.notification.OrderRecorder;
import observerorder.notification.PointService;
import observerorder.order.OrderService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * 「状態の更新」と「通知」は別操作、という注意の実演。
 * OrderService.notifyObservers のコメントに書いた、「別のスレッドが同じ注文を操作すると、
 * 通知の順序は保証できない」ことを、実際に観測する。
 */
@Tag("exploratory")
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class OrderRaceExploratoryTest {

  /**
   * スレッドAが確定し、スレッドBが「確定されるまで待って」キャンセルする。
   *
   * <p>
   * 順序が保証される方式(SINGLE_QUEUE / PARTITIONED)でも、
   * 「バスに入った順」が守られるだけで、「状態が変わった順」とは限らない。
   * Aが状態を更新した直後、通知する前に、Bがキャンセルして先に通知する、というすき間がある。
   * そのとき、バスには OrderCancelled → OrderPlaced の順で入り、
   * PointService には「確定前のキャンセル」として届く。
   *
   * <p>
   * 【観察のみ】不整合が0件になる環境もある(すき間は非常に短い)。
   * 件数を assert しないのは、そのため。確認するのは次の2つだけ:
   * 全イベントが処理されること、不整合1件につき、ちょうど1注文分(10ポイント)が残ること。
   */
  @ParameterizedTest
  @EnumSource(value = DeliveryMode.class, names = { "SINGLE_QUEUE", "PARTITIONED" })
  void cancelCanOvertakeTheNotificationOfPlaceAcrossThreads(DeliveryMode mode) throws Exception {
    int orderCount = 50_000;
    int pointsPerOrder = 10; // 金額1000円 → 10ポイント

    OrderService orderService = new OrderService();
    OrderRecorder recorder = new OrderRecorder();
    PointService pointService = new PointService();

    try (EventBus bus = new EventBus(mode, 4)) {
      recorder.subscribeTo(bus);
      pointService.subscribeTo(bus);
      orderService.observerRegister(bus);

      Thread placer = new Thread(() -> {
        for (int i = 0; i < orderCount; i++) {
          orderService.placeOrder("ORD-" + i, "customer-" + (i % 10), 1000);
        }
      }, "placer");

      Thread canceller = new Thread(() -> {
        for (int i = 0; i < orderCount; i++) {
          String orderId = "ORD-" + i;
          // 確定されるまで、キャンセルを繰り返す(まだなければ IllegalArgumentException)。
          while (true) {
            try {
              orderService.cancelOrder(orderId);
              break;
            } catch (IllegalArgumentException notPlacedYet) {
              Thread.onSpinWait();
            }
          }
        }
      }, "canceller");

      // テストが失敗しても、JVM の終了を妨げないようにする。
      placer.setDaemon(true);
      canceller.setDaemon(true);
      placer.start();
      canceller.start();
      placer.join(30_000);
      canceller.join(30_000);
      assertFalse(placer.isAlive() || canceller.isAlive(), "a worker thread did not finish");
    }

    int inconsistencies = pointService.incoinsistencies().size();
    observe("[%s] cancel overtook place %d times out of %d orders; points left=%d",
        mode, inconsistencies, orderCount, pointService.totalPoints());

    assertEquals(2 * orderCount, recorder.eventHistory().size());
    assertEquals(inconsistencies * pointsPerOrder, pointService.totalPoints());
  }
}