package observerorder.order;

/**
 * OrderObserver
 * Serviceでは相手が同期のバスなのか非同期のバスなのかは知らない
 * このインターフェースによってEventBusを非同期にしてもコードの呼び出し方は変わらない
 */
public interface OrderObserver {

  void onEvent(OrderEvent event);
}