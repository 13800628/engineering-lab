package observerorder;

import observerorder.monitor.OrderMonitor;
import observerorder.notification.EmailNotifier;
import observerorder.notification.PointService;
import observerorder.order.OrderCancelled;
import observerorder.order.OrderPlaced;
import observerorder.order.OrderService;

public class Main {

  public static void main(String[] args) {
    OrderService orderService = new OrderService();
    OrderMonitor monitor = new OrderMonitor();
    EmailNotifier emailNotifier = new EmailNotifier();
    PointService pointService = new PointService();

    monitor.addHandler(emailNotifier);
    monitor.addHandler(event -> {
      throw new IllegalArgumentException("demo this handler always fails");
    });
    monitor.addHandler(pointService);

    orderService.register(monitor);

    // 実行
    System.out.println("--- place orders ---");
    orderService.placeOrder("A-001", "alice", 2, 5000);
    orderService.placeOrder("A-002", "bob", 1, 1200);

    System.out.println("--- cansel ---");
    orderService.cancelOrder("A-001");
    try {
      orderService.cancelOrder("A-999");
    } catch (IllegalArgumentException e) {
      System.out.println("[error] " + e.getMessage());
    }

    System.out.println("--- summary ---");
    System.out.println("history size    : " + monitor.history().size());
    System.out.println("placed count    : " + monitor.countOf(OrderPlaced.class));
    System.out.println("cancelled count : " + monitor.countOf(OrderCancelled.class));
    System.out.println("failures        : " + monitor.failures().size());
    monitor.failures()
        .forEach(failure -> System.out.println("  - " + failure.event() + " -> " + failure.cause().getMessage()));
    System.out.println("alice points    : " + pointService.pointsOf("alice"));
    System.out.println("bob points      : " + pointService.pointsOf("bob"));
    System.out.println("mails sent      : " + emailNotifier.sentMails().size());
  }
}
