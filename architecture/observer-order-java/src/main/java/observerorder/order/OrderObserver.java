package main.java.observerorder.order;

public interface OrderObserver {
  void onEvent(OrderEvent event);
}
