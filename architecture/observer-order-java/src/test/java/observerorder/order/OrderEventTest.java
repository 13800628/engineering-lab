package observerorder.order;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class OrderEventTest {

  @Test
  void validValueAreaAccepted() {
    assertDoesNotThrow(() -> new OrderPlaced("0-1", "alice", 1, 100));
    assertDoesNotThrow(() -> new OrderCancelled("0-1", "alice", 100));
  }

  @Test
  void placedRejectsBlankOrderId() {
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced("", "alice", 1, 100));
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced(" ", "alice", 1, 100));
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced(null, "alice", 1, 100));
  }

  @Test
  void placedRejectsBlankCustomerId() {
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced("0-1", "", 1, 100));
  }

  @Test
  void placedRejectsZeroOrNegativeQuantity() {
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced("0-1", "alice", 0, 100));
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced("0-1", "alice", -1, 100));
  }

  @Test
  void placedRejectsZeroOrNegativeAmount() {
    assertThrows(IllegalArgumentException.class, () -> new OrderPlaced("0-1", "alice", 1, 0));
  }

  @Test
  void cancelledRejectsBlankOrderId() {
    assertThrows(IllegalArgumentException.class, () -> new OrderCancelled("", "alice", 100));
  }
}
