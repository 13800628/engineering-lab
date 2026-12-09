package observerorder.order;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

  private OrderService orderService;

  @BeforeEach
  void setUp() {
    orderService = new OrderService();
  }

  @Test
  void observerAreNotfiedInRegistrationOrder() {
    List<String> calls = new ArrayList<>();
    orderService.register(event -> calls.add("first"));
    orderService.register(event -> calls.add("second"));
    orderService.register(event -> calls.add("third"));

    orderService.placeOrder("O-1", "alice", 1, 1000);

    assertEquals(List.of("first", "second", "third"), calls);
  }

  @Test
  void unregisteredObserverIsNotNotified() {
    List<String> calls = new ArrayList<>();
    OrderObserver removed = event -> calls.add("removed");
    orderService.register(event -> calls.add("kept"));
    orderService.register(removed);

    orderService.unregister(removed);
    orderService.placeOrder("0-1", "alice", 1, 1000);
    assertEquals(List.of("kept"), calls);
  }

  @Test
  void observerCanUnregisterItselfDuringNotfication() {
    List<String> calls = new ArrayList<>();
    OrderObserver oneShot = new OrderObserver() {
      @Override
      public void onEvent(OrderEvent event) {
        calls.add("oneShot");
        orderService.unregister(this);
      }
    };
    orderService.register(oneShot);
    orderService.register(event -> calls.add("second"));
    orderService.register(event -> calls.add("third"));

    assertDoesNotThrow(() -> orderService.placeOrder("0-1", "alice", 1, 1000));
    assertEquals(List.of("oneShot", "second", "third"), calls);

    calls.clear();
    orderService.placeOrder("0-2", "alice", 1, 1000);
    assertEquals(List.of("second", "third"), calls);
  }

  @Test
  void observerUnregisterDuringNotificationsStillGetsCurrentEventButNotNull() {
    List<String> calls = new ArrayList<>();
    OrderObserver victim = event -> calls.add("victim");
    orderService.register(event -> {
      calls.add("remover");
      orderService.unregister(victim);
    });
    orderService.register(victim);

    orderService.placeOrder("0-1", "alice", 1, 1000);
    assertEquals(List.of("remover", "victim"), calls);

    calls.clear();
    orderService.placeOrder("0-2", "alice", 1, 1000);
    assertEquals(List.of("remover"), calls);
  }

  @Test
  void observerRegisteredDuringNotficationStartsFromNextEvent() {
    List<String> calls = new ArrayList<>();
    OrderObserver late = event -> calls.add("late");
    orderService.register(event -> {
      calls.add("early");
      orderService.register(late);
    });

    orderService.placeOrder("0-1", "alice", 1, 1000);
    assertEquals(List.of("early"), calls);

    calls.clear();
    orderService.placeOrder("0-2", "alice", 1, 1000);
    assertEquals(List.of("early", "late"), calls);
  }

  @Test
  void placeAndCancelPublishCorrenspondingEvents() {
    List<OrderEvent> receved = new ArrayList<>();
    orderService.register(receved::add);

    orderService.placeOrder("0-1", "alice", 2, 5000);
    orderService.cancelOrder("0-1");

    assertEquals(
        List.of(new OrderPlaced("0-1", "alice", 2, 5000),
            new OrderCancelled("0-1", "alice", 5000)),
        receved);
  }

  @Test
  void cancellingUnknownOrderFailsWithoutPublishingEvent() {
    List<OrderEvent> received = new ArrayList<>();
    orderService.register(received::add);

    assertThrows(IllegalArgumentException.class, () -> orderService.cancelOrder("NOPE"));
    assertTrue(received.isEmpty());
  }

  @Test
  void cancellingTwiceFails() {
    orderService.placeOrder("0-1", "alice", 1, 1000);
    orderService.cancelOrder("0-1");

    assertThrows(IllegalArgumentException.class, () -> orderService.cancelOrder("0-1"));
  }

  @Test
  void placingDuplicateOrderIdFails() {
    orderService.placeOrder("0-1", "alice", 1, 1000);

    assertThrows(IllegalArgumentException.class, () -> orderService.placeOrder("0-1", "bob", 1, 2000));
  }
}
