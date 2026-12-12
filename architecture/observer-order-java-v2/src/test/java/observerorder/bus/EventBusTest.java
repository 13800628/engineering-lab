package observerorder.bus;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import observerorder.order.OrderCancelled;
import observerorder.order.OrderDraftSaved;
import observerorder.order.OrderEvent;
import observerorder.order.OrderPlaced;

/**
 * EventBusTest
 */
class EventBusTest {

  private static final OrderDraftSaved DRAFT_SAVED = new OrderDraftSaved("ORD-1", "alice", 1, 1000);
  private static final OrderPlaced PLACED = new OrderPlaced("ORD-1", "alice", 1, 1000);
  private static final OrderCancelled CANCELLED = new OrderCancelled("ORD-1", "alice", 1000);

  private EventBus bus;

  @BeforeEach
  void setUp() {
    bus = new EventBus();
  }

  private void publishAll() {
    bus.onEvent(DRAFT_SAVED);
    bus.onEvent(PLACED);
    bus.onEvent(CANCELLED);
  }

  @Test
  void typedSubscriptionReceivesOnlyThatType() {
    List<OrderPlaced> receved = new ArrayList<>();
    bus.subscribe(OrderPlaced.class, receved::add);

    publishAll();

    assertEquals(List.of(PLACED), receved);
  }

  @Test
  void deliveryUsersIsInstanceSobaseTypeSubscriptionReceivesEverything() {
    List<OrderEvent> received = new ArrayList<>();
    bus.subscribe(OrderEvent.class, received::add);

    publishAll();

    assertEquals(List.of(DRAFT_SAVED, PLACED, CANCELLED), received);
  }

  @Test
  void handlersAreNotifiedInRegistionOrderAcrossType() {
    List<String> calls = new ArrayList<>();
    bus.subscribe(OrderPlaced.class, event -> calls.add("first"));
    bus.subscribe(OrderPlaced.class, event -> calls.add("second"));
    bus.subscribe(OrderPlaced.class, event -> calls.add("third"));

    bus.onEvent(PLACED);

    assertEquals(List.of("first", "second", "third"), calls);
  }

  @Test
  void unsubscribedHandlerIsNotNotified() {
    List<String> calls = new ArrayList<>();
    EventHandler<OrderPlaced> handler = event -> calls.add("handler");
    bus.subscribe(OrderPlaced.class, handler);
    bus.subscribe(OrderPlaced.class, event -> calls.add("kept"));

    bus.unsubscribe(OrderPlaced.class, handler);
    bus.onEvent(PLACED);

    assertEquals(List.of("kept"), calls);
  }

  @Test
  void handlerCanUnsubscribeItselfDuringDelivery() {
    List<String> calls = new ArrayList<>();
    EventHandler<OrderPlaced> oneShot = new EventHandler<OrderPlaced>() {
      @Override
      public void handle(OrderPlaced event) {
        calls.add("oneShot");
        bus.unsubscribe(OrderPlaced.class, this);
      }
    };
    bus.subscribe(OrderPlaced.class, oneShot);
    bus.subscribe(OrderPlaced.class, event -> calls.add("second"));
    bus.subscribe(OrderPlaced.class, event -> calls.add("third"));

    assertDoesNotThrow(() -> bus.onEvent(PLACED));
    assertEquals(List.of("oneShot", "second", "third"), calls);

    calls.clear();
    bus.onEvent(PLACED);
    assertEquals(List.of("second", "third"), calls);
  }

  @Test
  void handleSubscribedDuringDeliveryStartsFromNextEvent() {
    List<String> calls = new ArrayList<>();
    EventHandler<OrderPlaced> late = event -> calls.add("late");
    bus.subscribe(OrderPlaced.class, event -> {
      calls.add("early");
      bus.subscribe(OrderPlaced.class, late);
    });

    bus.onEvent(PLACED);
    assertEquals(List.of("early"), calls);

    calls.clear();
    bus.onEvent(PLACED);
    assertEquals(List.of("early", "late"), calls);
  }

  @Test
  void failingHandlerDoesNtoStopOthersAndFailureIsRecoreded() {
    List<String> calls = new ArrayList<>();
    bus.subscribe(OrderEvent.class, event -> calls.add("before"));
    bus.subscribe(OrderEvent.class, event -> {
      throw new IllegalStateException("boom");
    });
    bus.subscribe(OrderEvent.class, event -> calls.add("after"));

    assertDoesNotThrow(() -> bus.onEvent(PLACED));

    assertEquals(List.of("before", "after"), calls);

    assertEquals(1, bus.failures().size());
    HandlerFailure failure = bus.failures().get(0);
    assertEquals(PLACED, failure.event());
    assertEquals("boom", failure.cause().getMessage());
  }
}