package observerorder.notification;

import java.util.ArrayList;
import java.util.List;

import observerorder.monitor.OrderEventHandler;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;

public class EmailNotifier implements OrderEventHandler {
  private final List<String> sentMails = new ArrayList<>();

  @Override
  public void handle(OrderEvent event) {
    String mail = switch (event) {
      case OrderPlaced placed -> "to=%s subject=[Order confirmed] orderId=%s amount=%d"
          .formatted(placed.customerId(), placed.orderId(), placed.amount());
      case OrderCancelled canselled -> "to=%s subject=[Order canselled] orderId=%s amount=%d"
          .formatted(canselled.customerId(), canselled.orderId(), canselled.amount());
    };

    sentMails.add(mail);
    System.out.println("[EmailNotifier] " + mail);
  }

  public List<String> sentMails() {
    return List.copyOf(sentMails);
  }
}
