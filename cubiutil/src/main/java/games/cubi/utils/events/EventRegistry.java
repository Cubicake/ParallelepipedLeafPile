package games.cubi.utils.events;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.function.BiFunction;

/**
 * Each dispatch reads the handler array once, so registrations made during a callback take effect on subsequent dispatches.
 * Exceptions propagate immediately and stop delivery.
 */
public class EventRegistry<E extends Event> {
    private volatile BaseEventHandler<E>[] handlers;
    private final Map<CubiKey, BaseEventHandler<E>> fifo;
    private final OrderedHandlers<E> ordering;

    EventRegistry(boolean ordered) {
        ordering = ordered ? new OrderedHandlers<>() : null;
        fifo = ordered ? null : new LinkedHashMap<>();
    }

    public EventRegistry() {
        this(false);
    }

    /** Avoids creating the event when there are no handlers. */
    public boolean dispatch(Supplier<E> eventSupplier) {
        Objects.requireNonNull(eventSupplier, "eventSupplier");
        BaseEventHandler<E>[] current = handlers;
        return current == null || dispatchToHandlers(eventSupplier.get(), current);
    }

    /** Pass an Event constructor reference and the object to pass to the constructor **/
    public <A> boolean dispatch(Function<A, E> factory, A a) {
        BaseEventHandler<E>[] current = handlers;
        return current == null || dispatchToHandlers(factory.apply(a), current);
    }

    /** Pass an Event constructor reference and the two objects to pass to the constructor **/
    public <A, B> boolean dispatch(BiFunction<A, B, E> factory, A a, B b) {
        BaseEventHandler<E>[] current = handlers;
        return current == null || dispatchToHandlers(factory.apply(a, b), current);
    }

    /** Pass an Event constructor reference and the three objects to pass to the constructor **/
    public <A, B, C> boolean dispatch(TriFunction<A, B, C, E> factory, A a, B b, C c) {
        BaseEventHandler<E>[] current = handlers;
        return current == null || dispatchToHandlers(factory.apply(a, b, c), current);
    }

    @FunctionalInterface
    public interface TriFunction<A, B, C, R> {
        R apply(A a, B b, C c);
    }

    /** Returns true for plain events and false for cancelled events in a cancellable registry. */
    public boolean dispatch(E event) {
        return dispatchToHandlers(event, handlers);
    }

    private boolean dispatchToHandlers(E event, BaseEventHandler<E>[] current) {
        Objects.requireNonNull(event, "event");
        if (current != null) {
            for (BaseEventHandler<E> handler : current) handler.handle(event);
        }
        return isAllowed(event);
    }

    boolean isAllowed(E event) {
        return true;
    }

    public boolean isEmpty() {
        return handlers == null;
    }

    public synchronized void registerUnconditional(CubiKey key, BaseEventHandler<E> handler) {
        if (ordering != null) {
            registerOrdered(key, handler, Set.of(), Set.of(), false);
            return;
        }
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(handler, "handler");
        if (fifo.putIfAbsent(key, handler) != null) {
            throw new IllegalStateException("Handler key is already registered: " + key);
        }
        publishFifo();
    }

    final synchronized void registerOrdered(CubiKey key, BaseEventHandler<E> handler, Set<CubiKey> before, Set<CubiKey> after, boolean first) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(handler, "handler");
        handlers = ordering.add(key, handler, before, after, first);
    }

    final RegistrationBuilder stage(CubiKey key, BaseEventHandler<E> handler) {
        return new RegistrationBuilder(Objects.requireNonNull(key, "key"), Objects.requireNonNull(handler, "handler"));
    }

    @SuppressWarnings("unchecked")
    private void publishFifo() {
        handlers = fifo.isEmpty() ? null : fifo.values().toArray(BaseEventHandler[]::new);
    }

    public synchronized void unregister(CubiKey key) {
        Objects.requireNonNull(key, "key");
        if (ordering != null) {
            handlers = ordering.remove(key, handlers);
        } else if (fifo.remove(key) != null) {
            publishFifo();
        }
    }

    @FunctionalInterface
    public interface BaseEventHandler<E extends Event> {
        void handle(E event);
    }

    /**
     * Collects ordering constraints without exposing a partially configured registration to dispatch.
     * A builder remains retryable when registration fails because a currently active cycle is detected.
     * <p>
     * Registration builders are not designed to be stored, and are not thread-safe.
     */
    public final class RegistrationBuilder {
        private final CubiKey key;
        private final BaseEventHandler<E> handler;
        private final Set<CubiKey> before = new HashSet<>();
        private final Set<CubiKey> after = new HashSet<>();
        private boolean registered;

        private RegistrationBuilder(CubiKey key, BaseEventHandler<E> handler) {
            this.key = key;
            this.handler = handler;
        }

        public RegistrationBuilder before(CubiKey key) {
            validateConstraint(key, after);
            before.add(key);
            return this;
        }

        public RegistrationBuilder before(String namespace, String key) {
            return before(new CubiKey(namespace, key));
        }

        public RegistrationBuilder after(String namespace, String key) {
            return after(new CubiKey(namespace, key));
        }

        public RegistrationBuilder after(CubiKey key) {
            validateConstraint(key, before);
            after.add(key);
            return this;
        }

        public void register() {
            ensureNotRegistered();
            registerOrdered(key, handler, before, after, false);
            registered = true;
        }

        private void ensureNotRegistered() {
            if (registered) {
                throw new IllegalStateException("Handler registration has already completed: " + key);
            }
        }

        private void validateConstraint(CubiKey key, Set<CubiKey> opposite) {
            ensureNotRegistered();
            if (this.key.equals(Objects.requireNonNull(key, "Cannot order null CubiKey"))) {
                throw new IllegalArgumentException("Handler cannot be ordered relative to itself: " + key);
            }
            if (opposite.contains(key)) {
                throw new IllegalArgumentException("Handler " + this.key + " cannot run both before and after " + key);
            }
        }
    }
}
