package observerorder.notification;

import java.util.ArrayList;
import java.util.List;

import observerorder.bus.EventBus;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderDraftSaved;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;

public class OrderRecoder {

  private final List<OrderEvent> history = new ArrayList<>();
  private int draftSavedCount;
  private int placedCount;
  private int cancelledCount;

  public void subscribeTo(EventBus bus) {
    bus.subscribe(OrderEvent.class, this::onAnyEvent);
  }

  private void onAnyEvent(OrderEvent event) {
    history.add(event);

    switch (event) {
      case OrderDraftSaved draftSaved -> draftSavedCount++;
      case OrderPlaced placed -> placedCount++;
      case OrderCancelled cancelled -> cancelledCount++;
    }
  }

  public List<OrderEvent> history() {
    return List.copyOf(history);
  }

  public int draftSavedCount() {
    return draftSavedCount;
  }

  public int placedCount() {
    return placedCount;
  }

  public int cancelledCount() {
    return cancelledCount;
  }
}