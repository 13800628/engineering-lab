package observerorder.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import observerorder.monitor.OrderMonitor;
import observerorder.order.OrderService;

class EmailNotifierTest {

  @Test
  void mailsAreRecordedForPlacedAndCancelledWithoutFailures() {
    OrderService orderService = new OrderService();
    OrderMonitor monitor = new OrderMonitor();
    EmailNotifier emailNotifier = new EmailNotifier();
    monitor.addHandler(emailNotifier);
    orderService.register(monitor);

    orderService.placeOrder("0-1", "alice", 1, 1000);
    orderService.cancelOrder("0-1");

    List<String> mails = emailNotifier.sentMails();
    assertEquals(2, mails.size());
    assertTrue(mails.get(0).contains("Order confirmed"));
    assertTrue(mails.get(1).contains("Order confirmed"));

    assertEquals(List.of(), monitor.failures());
  }
}
