package observerorder.notification;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import observerorder.bus.EventBus;
import observerorder.order.OrderDraftSaved;
import observerorder.order.OrderPlaced;

/**
 * DraftTracker
 */
public class DraftTracker {

  private final Map<String, OrderDraftSaved> drafts = new LinkedHashMap<>();

  public void subscribeTo(EventBus bus) {
    bus.subscribe(OrderDraftSaved.class, this::onDraftSaved);
    bus.subscribe(OrderPlaced.class, this::onOrderPlaced);
  }

  private void onDraftSaved(OrderDraftSaved event) {
    drafts.put(event.orderId(), event);
    System.out.printf("[DraftTracker] draft saved: %s (drafts: %d)%n", event.orderId(), drafts.size());
  }

  private void onOrderPlaced(OrderPlaced event) {
    if (drafts.remove(event.orderId()) != null) {
      System.out.printf("[DraftTracker] drafrt confirmed: %s (drafts: %d)%n", event.orderId(), drafts.size());
    }
  }

  public List<OrderDraftSaved> drafts() {
    return List.copyOf(drafts.values());
  }

  public boolean hasDraft(String orderId) {
    return drafts.containsKey(orderId);
  }
}