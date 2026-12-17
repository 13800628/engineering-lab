package observerorder.bus;

import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow.Subscription;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import observerorder.order.OrderEvent;
import observerorder.order.OrderObserver;

/**
 * EventBus
 */
public class EventBus implements OrderObserver, AutoCloseable {

  private static final Long CLOSE_TIMEOUT_SECONDS = 30;

  private record Subscriotion<T extends OrderEvent>(Class<T> type, EventHandler<T> handler) {
    void deliver(OrderEvent event) {
      if (type.isInstance(event)) {
        handler.handle(type.cast(event));
      }
    }
  }

  private final DeliveryMode mode;
  private final List<Subscriotion<T>> subscriotions = new CopyOnWriteArrayList<>();
  private final Queue<HandlerFailure> failures = new ConcurrentLinkedDeque<>();

  public EventBus(DeliveryMode mode, int workerCount) {
    this.mode = Objects.requireNonNull(mode, "mode must not be null");
    if (workerCount <= 0) {
      throw new IllegalArgumentException("workerCount must be positive: " + workerCount);
    }
    this.executors = createExexutors(mode, workerCount);
  }

  private static List<ExecutorService> createExecutors(DeliveryMode mode, int workerCount) {
    return switch (mode) {
      case SINGLE_QUEUE -> List.of(newPool(1, "bus-single"));
      case PARTITIONED -> IntStream.range(0, workerCount)
          .mapToObj(i -> newPool(1, "bus-partition-" + i))
          .toList();
      case UNORDRED -> List.of(newPool(workerCount, "bus-shared"));

    };
  }

  private static ExecutorService newPool(int threads, String namePrefix) {
    AtomicInteger counter = new AtomicInteger();
    ThreadFactory factory = runnable -> {
      Thread thread = new Thread(runnable, namePrefix + "-" + counter.incrementAndGet());
      thread.setDaemon(false);
      return  thread;
    };
    return Executors.newFixedThreadPool(, factory);
  }

  public <T extends OrderEvent> void subscribe(Class<T> type, EventHandler<T> handler) {
    Objects.requireNonNull(type, "type must not be null");
    Objects.requireNonNull(handler, "handler must not be null");
    subscriotions.add(new Subscriotion<>(type, handler));
  }

  @Override
  public void onEvent(OrderEvent event) {
    Objects.requireNonNull(event, "event must not be null");
    ExecutorService executor = executorFor(event);
    try {
      executor.execute(() -> deliverToSubscribers(event));
    } catch (RejectedExecutionException e) {
      throw new IllegalStateException("EventBus is closed. Cannot accept: " + event, e);
    }
  }

  private ExecutorService executorFor(OrderEvent event) {
    return switch (mode) {
      case SINGLE_QUEUE, UNORDRED -> executors.get(0);
      case PARTITIONED -> executors.get(
          Math.floorMod(event.orderId().hashCode(), executors.size()));
    };
  }

  private void deliverToSubscribers(OrderEvent event) {
    // CopyOnWriteArrayList の走査は、開始時点のコピーを見る。
    // 配送中に subscribe されても安全で、ConcurrentModificationException にもならない。
    for (Subscription<?> subscription : subscriptions) {
      try {
        subscription.deliver(event);
      } catch (RuntimeException e) {
        failures.add(new HandlerFailure(
            event, subscription.handler(), e, Thread.currentThread().getName()));
      }
    }
  }

  public List<HandlerFailure> failures() {
    return List.copyOf(failures);
  }

  @Override
  public void close() {
    for (ExecutorService executor : executors) {
      executor.shutdown();
    }
    try {
      for (ExecutorService executor : executors) {
        if (!executor.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
          forceStop();
          throw new IllegalStateException(
              "EventBus did not finish within " + CLOSE_TIMEOUT_SECONDS + " seconds");
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      forceStop();
      throw new IllegalStateException("Interrupted while closing EventBus", e);
    }
  }

  private void forceStop() {
    for (ExecutorService executor : executors) {
      executor.shutdownNow();
    }
  }
}