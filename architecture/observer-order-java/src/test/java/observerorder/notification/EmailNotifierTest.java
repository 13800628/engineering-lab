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

    orderService.placeOrder("O-1", "alice", 1, 1000);
    orderService.cancelOrder("O-1");

    List<String> mails = emailNotifier.sentMails();
    assertEquals(
        List.of("to=alice subject=[Order confirmed] orderId=O-1 amount=1000",
            "to=alice subject=[Order cancelled] orderId=O-1 amount=1000"),
        mails);

    assertEquals(List.of(), monitor.failures());
  }
}
