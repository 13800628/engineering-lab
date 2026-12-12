package observerorder.notification;

import java.util.ArrayList;
import java.util.List;

import observerorder.bus.EventBus;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderPlaced;

/**
 * EmailNotifier
 */
public class EmailNotifier {

  private final List<String> sentEmails = new ArrayList<>();

  public void subscribeTo(EventBus bus) {
    bus.subscribe(OrderPlaced.class, this::onOrderPlaced);
    bus.subscribe(OrderCancelled.class, this::onOrderCancelled);
  }

  private void onOrderPlaced(OrderPlaced event) {
    send("to=%s subject=[Order confirmed] orderId=%s amount=%d"
        .formatted(event.customerId(), event.orderId(), event.amount()));
  }

  private void onOrderCancelled(OrderCancelled event) {
    send("to=%s subject=[Order cancelled] orderId=%s amount=%d"
        .formatted(event.customerId(), event.orderId(), event.amount()));
  }

  private void send(String mail) {
    sentEmails.add(mail);
    System.out.println("[EmailNotifier] " + mail);
  }

  public List<String> sentMails() {
    return List.copyOf(sentMails());
  }
}