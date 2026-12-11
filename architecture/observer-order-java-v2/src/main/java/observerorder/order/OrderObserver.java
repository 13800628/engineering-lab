package observerorder.order;

@FunctionalInterface
public interface OrderObserver {

  void onEvent(OrderEvent event);
}