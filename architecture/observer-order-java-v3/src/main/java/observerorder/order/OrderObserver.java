package observerorder.order;

/**
 * OrderObserver
 */
public interface OrderObserver {

  void onEvent(OrderEvent event);
}