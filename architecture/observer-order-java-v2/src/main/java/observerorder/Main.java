package observerorder;

import observerorder.bus.EventBus;
import observerorder.notification.DraftTracker;
import observerorder.notification.EmailNotifier;
import observerorder.notification.OrderRecoder;
import observerorder.notification.PointService;
import observerorder.order.OrderDraftSaved;
import observerorder.order.OrderEvent;
import observerorder.order.OrderService;

public class Main {

  public static void main(String[] args) {
    OrderService orderService = new OrderService();
    EventBus bus = new EventBus();
    OrderRecoder recorder = new OrderRecoder();
    DraftTracker draftTracker = new DraftTracker();
    EmailNotifier emailNotifier = new EmailNotifier();
    PointService pointService = new PointService();

    recorder.subscribeTo(bus);
    draftTracker.subscribeTo(bus);

    bus.subscribe(OrderEvent.class, event -> {
      throw new IllegalArgumentException("demo: this subscriber always fails");
    });
    emailNotifier.subscribeTo(bus);
    pointService.subscribeTo(bus);

    orderService.register(bus);

    System.out.println("--- save draft ---");
    orderService.saveDraft("D-001", "alice", 2, 5000);
    System.out.println("drafts: " + draftIds(draftTracker));

    System.out.println("--- confilm draft ---");
    orderService.confirmDraft("D-001");
    System.out.println("drafts: " + draftIds(draftTracker));

    System.out.println("--- place order directly ---");
    orderService.placeOrder("A-002", "bob", 1, 1200);

    System.out.println("--- cancel ---");
    orderService.cancelOrder("A-001");

    System.out.println("--- invalid operations ---");
    orderService.saveDraft("D-003", "carol", 1, 800);
    tryOperation("cancel a draft", () -> orderService.cancelOrder("D-003"));
    tryOperation("confirm a non-draft order", () -> orderService.confirmDraft("A-002"));
    tryOperation("cancel an unknown order", () -> orderService.cancelOrder("X-999"));

    System.out.println("--- summary ---");
    System.out.println("history size     : " + recorder.history().size());
    System.out.println("draft saved      : " + recorder.draftSavedCount());
    System.out.println("placed           : " + recorder.placedCount());
    System.out.println("cancelled        : " + recorder.cancelledCount());
    System.out.println("failures         : " + bus.failures().size());
    System.out.println("alice points     : " + pointService.pointsOf("alice"));
    System.out.println("bob points       : " + pointService.pointsOf("bob"));
    System.out.println("mails sent       : " + emailNotifier.sentMails().size());
    System.out.println("drafts remaining : " + draftIds(draftTracker));
  }

  private static java.util.List<String> draftIds(DraftTracker draftTracker) {
    return draftTracker.drafts().stream().map(OrderDraftSaved::orderId).toList();
  }

  private static void tryOperation(String label, Runnable operation) {
    try {
      operation.run();
      System.out.println("[unexpected] " + label + " succeded");
    } catch (IllegalArgumentException | IllegalStateException e) {
      System.out.println("[error] " + label + e.getMessage());
    }
  }
}
