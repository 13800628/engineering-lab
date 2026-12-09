package main.java.observerorder.monitor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import main.java.observerorder.order.OrderEvent;
import main.java.observerorder.order.OrderObserver;

public class OrderMonitor implements OrderObserver {
  private final List<OrderEventHandler> handlers = new ArrayList<>();
  private final List<OrderEvent> history = new ArrayList<>();
  private final Map<Class<? extends OrderEvent>, Integer> countsByType = new LinkedHashMap<>();
  private final List<HandlerFailure> failures = new ArrayList<>();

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
    history.add(event);
    countsByType.merge(event.getClass(), 1, Integer::sum);

    for (OrderEventHandler handler : List.copyOf(handlers)) {
      try {
        handler.handle(event);
      } catch (RuntimeException e) {
        failures.add(new HandlerFailure(event, handlers, e));
      }
    }
  }

  public List<OrderEvent> history() {
    return List.copyOf(history);
  }

  public int countOf(Class<? extends OrderEvent> type) {
    return contentsByType.getDefault(type, 0);
  }

  public List<HandlerFailure> failures() {
    return List.copyOf(failures);
  }
}
