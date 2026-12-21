package games.cubi.utils.events;

import org.junit.jupiter.api.Test;

import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class OrderedEventRegistryTest {
    private static final class Notice extends Event {
        final StringBuilder trace = new StringBuilder();
    }

    private static CubiKey key(String value) {
        return CubiKey.from(OrderedEventRegistryTest.class, value);
    }

    private final OrderedEventRegistry<Notice> registry = new OrderedEventRegistry<>();

    @Test
    void nullInputsAreRejectedBeforeDelivery() {
        assertThrows(NullPointerException.class, () -> registry.dispatch((Notice) null));
        assertThrows(NullPointerException.class, () -> registry.dispatch((Supplier<Notice>) null));
        registry.registerFirst(key("first"), e -> fail("Null event reached a handler"));
        assertThrows(NullPointerException.class, () -> registry.dispatch((Notice) null));
        assertThrows(NullPointerException.class, () -> registry.dispatch(() -> null));
    }

    @Test
    void localClassDoesNotMatchCanonicalNamespace() {
        class Local {}
        assertFalse(key("test").equals(Local.class, "test"));
    }

    @Test
    void dependenciesOverridePlacementAndReactivateAfterRemoval() {
        var middle = registry.addHandler(key("middle"), e -> e.trace.append("M"))
                .after(key("start")).before(key("end"));
        assertTrue(registry.dispatch(() -> fail("Staged handlers should not create events")));
        middle.register();
        registry.registerFirst(key("end"), e -> e.trace.append("E"));
        registry.registerLast(key("start"), e -> e.trace.append("S"));

        Notice notice = new Notice();
        assertTrue(registry.dispatch(notice));
        assertFalse(notice.isCancelled());
        assertEquals("SME", notice.trace.toString());

        registry.unregister(key("start"));
        registry.dispatch(notice);
        registry.registerLast(key("start"), e -> e.trace.append("S"));
        registry.dispatch(notice);
        assertEquals("SMEMESME", notice.trace.toString());
    }

    @Test
    void readyHandlersRespectFirstAndLastPlacement() {
        registry.registerLast(key("c"), e -> e.trace.append("C"));
        registry.registerFirst(key("b"), e -> e.trace.append("B"));
        registry.registerUnconditional(key("d"), e -> e.trace.append("D"));
        registry.registerFirst(key("a"), e -> e.trace.append("A"));
        Notice notice = new Notice();
        registry.dispatch(notice);
        assertEquals("ABCD", notice.trace.toString());
    }

    @Test
    void failedCycleLeavesPublishedOrderAndBuilderRetryable() {
        registry.addHandler(key("a"), e -> e.trace.append("A")).before(key("b")).register();
        var builder = registry.addHandler(key("b"), e -> e.trace.append("B")).before(key("a"));
        assertThrows(IllegalStateException.class, builder::register);
        Notice notice = new Notice();
        registry.dispatch(notice);
        assertEquals("A", notice.trace.toString());
        registry.unregister(key("a"));
        builder.register();
        registry.dispatch(notice);
        assertEquals("AB", notice.trace.toString());
    }

    @Test
    void removingHandlersDuringDispatchKeepsCurrentSnapshot() {
        CubiKey first = key("first");
        registry.registerFirst(first, e -> {
            registry.unregister(first);
            registry.unregister(key("second"));
            e.trace.append("H");
        });
        registry.registerLast(key("second"), e -> e.trace.append("S"));
        Notice notice = new Notice();
        assertTrue(registry.dispatch(() -> notice));
        assertEquals("HS", notice.trace.toString());
        assertTrue(registry.isEmpty());
        assertTrue(registry.dispatch(() -> fail("Removed callbacks should not create events")));
    }

    @Test
    void removingOneKeyForARepeatedHandlerPreservesTheOthersPosition() {
        EventRegistry.BaseEventHandler<Notice> repeated = e -> e.trace.append("A");
        registry.registerLast(key("first"), repeated);
        registry.registerLast(key("middle"), e -> e.trace.append("B"));
        registry.registerLast(key("last"), repeated);
        registry.unregister(key("last"));
        Notice notice = new Notice();
        assertTrue(registry.dispatch(() -> notice));
        assertEquals("AB", notice.trace.toString());
    }

    @Test
    void failureStopsDeliveryToLaterHandlers() {
        RuntimeException failure = new RuntimeException();
        registry.registerFirst(key("throw"), e -> { throw failure; });
        registry.registerLast(key("later"), e -> fail("Handler ran after failure"));
        assertSame(failure, assertThrows(RuntimeException.class, () -> registry.dispatch(new Notice())));
    }
}
