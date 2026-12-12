package observerorder.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * OrderSeviceTest
 */
class OrderSeviceTest {

  private OrderService orderService;
  private List<OrderEvent> recived;

  @BeforeEach
  void setUp() {
    orderService = new OrderService();
    recived = new ArrayList<>();
    orderService.register(recived::add);
  }

  // 同じ引数が多々あるのでデフォルト引数として定義か
  @Test
  void saveDraftPublishesOrderDraftsSavedAndStatusIsDraft() {
    orderService.saveDraft("ORD-1", "alice", 2, 5000);

    assertEquals(List.of(new OrderDraftSaved("ORD-1", "alice", 2, 5000)), recived);
    assertEquals(Optional.of(OrderStatus.DRAFT), orderService.statusOf("ORD-1"));
  }

  @Test
  void confirmDraftPublishesOrderPlacedWithDraftContains() {
    orderService.saveDraft("ORD-1", "alice", 2, 5000);
    orderService.confirmDraft("ORD-1");

    assertEquals(
        List.of(new OrderDraftSaved("ORD-1", "alice", 2, 5000),
            new OrderPlaced("ORD-1", "alice", 2, 5000)),
        recived);
    assertEquals(Optional.of(OrderStatus.PLACED), orderService.statusOf("ORD-1"));
  }

  @Test
  void placeOrderCreatePlacedOrderDirectly() {
    orderService.placeOrder("ORD-1", "alice", 1, 1000);

    assertEquals(List.of(new OrderPlaced("ORD-1", "alice", 1, 1000)), recived);
    assertEquals(Optional.of(OrderStatus.PLACED), orderService.statusOf("ORD-1"));
  }

  @Test
  void cnacelPlacedOrderPublishesOrderCancelled() {
    orderService.placeOrder("ORD-1", "alice", 1, 1000);
    orderService.cancelOrder("ORD-1");

    assertEquals(new OrderCancelled("ORD-1", "alice", 1000), recived.get(1));
    assertEquals(Optional.of(OrderStatus.CANCELLED), orderService.statusOf("ORD-1"));
  }

  @Test
  void confirmingTwiceFailsWithoutPublishingEvent() {
    orderService.saveDraft("ORD-1", "alice", 2, 5000);
    orderService.confirmDraft("ORD-1");

    assertThrows(IllegalStateException.class, () -> orderService.confirmDraft("ORD-1"));
    assertEquals(2, recived.size());
  }

  @Test
  void confirmingDirectlyPlacedOrderFails() {
    orderService.placeOrder("ORD-1", "alice", 1, 1000);

    assertThrows(IllegalStateException.class, () -> orderService.confirmDraft("ORD-1"));

  }

  @Test
  void cancellingDrafrFailsAndKeepsDraft() {
    orderService.placeOrder("ORD-1", "alice", 1, 1000);

    assertThrows(IllegalStateException.class, () -> orderService.cancelOrder("ORD-1"));
    assertEquals(Optional.of(OrderStatus.DRAFT), orderService.statusOf("ORD-1"));
    assertEquals(1, recived.size());
  }

  @Test
  void cancellingTwiceFails() {
    orderService.placeOrder("ORD-1", "alice", 1, 1000);
    orderService.cancelOrder("ORD-1");

    assertThrows(IllegalStateException.class, () -> orderService.cancelOrder("ORD-1"));
  }

  @Test
  void operationOnUnknownOrderFail() {
    assertThrows(IllegalArgumentException.class, () -> orderService.confirmDraft("NOPE"));
    assertThrows(IllegalArgumentException.class, () -> orderService.cancelOrder("NOPE"));
    assertEquals(List.of(), recived);
  }

  @Test
  void duplicateOrderIdFails() {
    orderService.saveDraft("ORD-1", "alice", 1, 1000);

    assertThrows(IllegalArgumentException.class, () -> orderService.placeOrder("ORD-1", "bob", 1, 2000));
    assertThrows(IllegalArgumentException.class, () -> orderService.saveDraft("ORD-1", "bob", 1, 2000));
  }

  @Test
  void invalidValuesAreRejectedBeforeAnyStatusChange() {
    assertThrows(IllegalArgumentException.class, () -> orderService.saveDraft("", "alice", 1, 1000));
    assertThrows(IllegalArgumentException.class, () -> orderService.saveDraft("ORD-1", "alice", 1, 1000));

    assertEquals(Optional.empty(), orderService.statusOf("ORD-1"));
    assertEquals(List.of(), recived);
  }

  @Test
  void unregisteredObserverIsNotNotified() {
    List<OrderEvent> other = new ArrayList<>();
    OrderObserver removed = other::add;
    orderService.register(removed);
    orderService.unregister(removed);

    orderService.saveDraft("ORD-1", "alice", 1, 1000);
    assertEquals(List.of(), other);
  }
}