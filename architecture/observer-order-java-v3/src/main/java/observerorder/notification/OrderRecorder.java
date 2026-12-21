package observerorder.notification;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedDeque;

import observerorder.bus.EventBus;
import observerorder.order.OrderEvent;

/**
 * OrderRecorder
 */
public class OrderRecorder {

  private final Queue<OrderEvent> history = new ConcurrentLinkedDeque<>();

  public void subscribeTo(EventBus bus) {
    bus.subscribe(OrderEvent.class, history::add);
  }

  // 受信したイベントの履歴
  public List<OrderEvent> eventHistory() {
    return List.copyOf(history);
  }
}