package observerorder.bus;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import observerorder.order.OrderEvent;
import observerorder.order.OrderObserver;

public class EventBus implements OrderObserver {

  private record Subscriotion<T extends OrderEvent>(Class<T> type, EventHandler<T> handler) {

    void delever(OrderEvent event) {
      if (type.isInstance(event)) {
        handler.handle(type.cast(event));
      }
    }
  }

  private final List<Subscriotion<?>> subscriptions = new ArrayList<>();
  private final List<HandlerFailure> failures = new ArrayList<>();

  public <T extends OrderEvent> void subscribe(Class<T> type, EventHandler<T> handler) {
    Objects.requireNonNull(type, "type must not be null");
    Objects.requireNonNull(handler, "hanlder must not be null");
    subscriptions.add(new Subscriotion<>(type, handler));
  }

  public <T extends OrderEvent> void unsubscribe(Class<T> type, EventHandler<T> handler) {
    subscriptions.removeIf(
        subscription -> subscription.type().equals(type) && subscription.handler().equals(handler));
  }

  @Override
  public void onEvent(OrderEvent event) {
    for (Subscriotion<?> subscriotion : List.copyOf(subscriptions)) {
      try {
        subscriotion.delever(event);
      } catch (RuntimeException e) {
        failures.add(new HandlerFailure(event, subscriotion.handler(), e));
      }
    }
  }

  public List<HandlerFailure> failures() {
    return List.copyOf(failures);
  }
}