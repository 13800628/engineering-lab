package observerorder.monitor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import observerorder.order.OrderEvent;
import observerorder.order.OrderObserver;

// 注文と通知側との間に立つ監視役
/**
 * 注文側からだと一つのOrderService
 * 通知側からするとイベントを届けてくれるものになる
 */
public class OrderMonitor implements OrderObserver {
  private final List<OrderEventHandler> handlers = new ArrayList<>();
  private final List<OrderEvent> history = new ArrayList<>();

  // イベントの種類ごとの件数。種類が増えても自動で加算される
  private final Map<Class<? extends OrderEvent>, Integer> countsByType = new LinkedHashMap<>();

  private final List<HandlerFailure> failures = new ArrayList<>();

  // 通知側ハンドラの登録
  public void addHandler(OrderEventHandler handler) {
    Objects.requireNonNull(handler, "handler must not be null");
    if (!handlers.contains(handler)) {
      handlers.add(handler);
    }
  }

  public void removeHandler(OrderEventHandler handler) {
    handlers.remove(handler);
  }

  @Override
  public void onEvent(OrderEvent event) {
    // このイベントを受け取ったという事実は残して調査しやすくするために、先に記録する
    history.add(event);
    countsByType.merge(event.getClass(), 1, Integer::sum);

    // 同じようにスナップショットでループさせる
    for (OrderEventHandler handler : List.copyOf(handlers)) {
      try {
        handler.handle(event);
      } catch (RuntimeException e) {
        failures.add(new HandlerFailure(event, handler, e));
      }
    }
  }

  // --- コピーを返す ---

  public List<OrderEvent> history() {
    return List.copyOf(history);
  }

  public int countOf(Class<? extends OrderEvent> type) {
    return countsByType.getOrDefault(type, 0);
  }

  public List<HandlerFailure> failures() {
    return List.copyOf(failures);
  }
}
