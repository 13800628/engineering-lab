package observerorder.monitor;

import observerorder.order.OrderEvent;

// 例外だけのどんなものがあったかを調べるためのもの
// 必要であれば拡張か似たようなものが増えるなら統合して抽象化化
public record HandlerFailure(OrderEvent event, OrderEventHandler handler, RuntimeException cause) {

}
