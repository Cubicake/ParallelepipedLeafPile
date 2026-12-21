package games.cubi.utils;

import games.cubi.utils.events.CubiKey;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ImplementationRegistryTest {
    private static final CubiKey FIRST = CubiKey.from(ImplementationRegistryTest.class, "first");
    private static final CubiKey SECOND = CubiKey.from(ImplementationRegistryTest.class, "second");
    private final ImplementationRegistry<String> registry = new ImplementationRegistry<>();

    @Test
    void firstRegistrationRemainsFallbackWhenReplacedOrListenersAbstain() {
        assertThrows(IllegalStateException.class, registry::getDefault);
        assertTrue(registry.registerSilently(FIRST, () -> "first"));
        registry.register(SECOND, () -> fail("Unused supplier"));
        assertEquals("first", registry.getDefault());
        registry.forceRegister(FIRST, () -> "replacement");
        registry.getSelectionEvent().registerLast(SECOND, event -> assertNull(event.getSelected()));
        assertEquals("replacement", registry.getDefault());
    }

    @Test
    void lastEligibleListenerWinsInDependencyOrder() {
        AtomicBoolean enabled = new AtomicBoolean();
        registry.register(FIRST, () -> "first");
        registry.register(SECOND, () -> "second");
        registry.getSelectionEvent().addHandler(SECOND, event -> {
            assertEquals(FIRST, event.getSelected());
            if (enabled.get()) event.select(SECOND);
        }).after(FIRST).register();
        registry.getSelectionEvent().registerLast(FIRST, event -> event.select(FIRST));
        registry.freeze();

        assertEquals("first", registry.getDefault());
        enabled.set(true);
        assertEquals("second", registry.getDefault());
    }

    @Test
    void freezeClosesSelectionGetterButAllowsDispatchAndForcedSuppliers() {
        registry.register(FIRST, () -> "first");
        registry.getSelectionEvent().registerLast(FIRST, event -> event.select(FIRST));
        registry.freeze();

        assertThrows(IllegalStateException.class, registry::getSelectionEvent);
        assertThrows(IllegalStateException.class, () -> registry.register(SECOND, () -> "second"));
        assertFalse(registry.registerSilently(SECOND, () -> "second"));
        registry.forceRegister(SECOND, () -> "forced");
        assertEquals("forced", registry.getFrom(SECOND));
        assertEquals("first", registry.getDefault());
    }

    @Test
    void unknownSelectionFailsWithoutUsingFallback() {
        registry.register(FIRST, () -> fail("Unexpected fallback"));
        registry.getSelectionEvent().registerLast(SECOND, event -> event.select(SECOND));
        assertTrue(assertThrows(IllegalArgumentException.class, registry::getDefault).getMessage().contains(SECOND.toString()));
    }
}
