package observerorder.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import observerorder.monitor.OrderMonitor;
import observerorder.order.OrderService;

class PointServiceTest {
  private OrderService orderService;
  private PointService pointService;

  @BeforeEach
  void setUp() {
    orderService = new OrderService();
    OrderMonitor moniter = new OrderMonitor();
    pointService = new PointService();
    moniter.addHandler(pointService);
    orderService.register(moniter);
  }

  @Test
  void pointsAreAddedWhenOrderIsPlaced() {
    orderService.placeOrder("0-1", "alice", 2, 5000);
    assertEquals(50, pointService.pointsOf("alice"));

    orderService.placeOrder("0-2", "alice", 1, 3000);
    assertEquals(80, pointService.pointsOf("alice"));
  }

  @Test
  void pointAreSubstractedWhenOrderIsCancelled() {
    orderService.placeOrder("0-1", "alice", 2, 5000);
    orderService.placeOrder("0-2", "alice", 1, 3000);

    orderService.cancelOrder("0-1");

    assertEquals(30, pointService.pointsOf("alice"));
  }

  @Test
  void customersAreTrackedSeparately() {
    orderService.placeOrder("0-1", "alice", 1, 1000);
    orderService.placeOrder("0-2", "bob", 1, 2000);

    assertEquals(10, pointService.pointsOf("alice"));
    assertEquals(20, pointService.pointsOf("bob"));
    assertEquals(0, pointService.pointsOf("carol"));
  }
}
