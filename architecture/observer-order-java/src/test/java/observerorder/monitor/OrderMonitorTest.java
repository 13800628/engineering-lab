package observerorder.monitor;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import observerorder.order.OrderCancelled;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;
import observerorder.order.OrderService;

class OrderMonitorTest {

  private OrderService orderService;
  private OrderMonitor monitor;

  @BeforeEach
  void setUp() {
    orderService = new OrderService();
    monitor = new OrderMonitor();
    orderService.register(monitor);
  }

  @Test
  void historyAndCountsAreRecorded() {
    orderService.placeOrder("0-1", "alice", 1, 1000);
    orderService.placeOrder("0-2", "bob", 2, 3000);
    orderService.cancelOrder("0-1");
    ;

    List<OrderEvent> history = monitor.history();
    assertEquals(3, history.size());
    assertInstanceOf(OrderPlaced.class, history.get(0));
    assertInstanceOf(OrderPlaced.class, history.get(1));
    assertInstanceOf(OrderCancelled.class, history.get(2));

    assertEquals(2, monitor.countOf(OrderPlaced.class));
    assertEquals(1, monitor.countOf(OrderCancelled.class));
  }

  @Test
  void handlersAreNotifiedInRegistrationOrder() {
    List<String> calls = new ArrayList<>();
    monitor.addHandler(event -> calls.add("first"));
    monitor.addHandler(event -> calls.add("second"));

    orderService.placeOrder("0-1", "alice", 1, 1000);

    assertEquals(List.of("first", "second"), calls);
  }

  @Test
  void newHandlerCanBeAddedWithoutTouchingOrderService() {
    orderService.placeOrder("0-1", "alice", 1, 1000);

    List<OrderEvent> audit = new ArrayList<>();
    monitor.addHandler(audit::add);
    orderService.placeOrder("0-2", "bob", 1, 2000);

    assertEquals(List.of(new OrderPlaced("0-2", "bob", 1, 2000)), audit);
  }

  @Test
  void removeHandlerIsNtNotified() {
    List<String> calls = new ArrayList<>();
    OrderEventHandler handler = event -> calls.add("handler");
    monitor.addHandler(handler);
    monitor.removeHandler(handler);

    orderService.placeOrder("0-1", "alice", 1, 1000);

    assertEquals(List.of(), calls);
  }

  @Test
  void failingHanderDoesNotStopOtherAndFailureIsRecorded() {
    List<String> calls = new ArrayList<>();
    monitor.addHandler(event -> calls.add("before"));
    monitor.addHandler(event -> {
      throw new IllegalArgumentException("boom");
    });
    monitor.addHandler(event -> calls.add("after"));

    assertDoesNotThrow(() -> orderService.placeOrder("0-1", "alice", 1, 1000));

    assertEquals(List.of("before", "after"), calls);

    assertEquals(1, monitor.failures().size());
    HandlerFailure failure = monitor.failures().get(0);
    assertEquals(new OrderPlaced("0-1", "alice", 1, 1000), failure.event());
    assertEquals(1, monitor.history().size());
  }
}
