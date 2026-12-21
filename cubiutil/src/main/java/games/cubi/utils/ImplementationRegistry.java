/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Copyright © 2026 Cubicake.
 * This file is part of RaycastedAntiESP. RaycastedAntiESP is free software: you can redistribute it and/or
 * modify it under the terms of the GNU Affero General Public License v3.0 only, which can be accessed at
 * https://www.gnu.org/licenses/agpl-3.0.html. See README.md for warranty disclaimer and further information.
 */

package games.cubi.utils;

import games.cubi.utils.events.CubiKey;
import games.cubi.utils.events.Event;
import games.cubi.utils.events.OrderedEventRegistry;

import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.Supplier;

public final class ImplementationRegistry<I> {
    private final OrderedEventRegistry<SelectionEvent> selection = new OrderedEventRegistry<>();
    private final LinkedHashMap<CubiKey, Supplier<I>> implementations;
    private boolean frozen;

    public static final class SelectionEvent extends Event {
        private CubiKey selected;

        /** Null until a listener chooses an implementation. */
        public CubiKey getSelected() {
            return selected;
        }

        /** Replaces any earlier choice. Leave the event untouched if your preconditions fail. */
        public void select(CubiKey key) {
            selected = Objects.requireNonNull(key);
        }
    }

    public ImplementationRegistry() {
        implementations = new LinkedHashMap<>();
    }

    public ImplementationRegistry(int initialCapacity, float loadFactor) {
        implementations = new LinkedHashMap<>(initialCapacity, loadFactor);
    }

    public void register(CubiKey key, Supplier<I> supplier) {
        if (!registerSilently(key, supplier)) throw new IllegalStateException("Cannot register implementation " + key + " after registry was frozen");
    }

    public synchronized boolean registerSilently(CubiKey key, Supplier<I> supplier) {
        if (frozen) return false;
        forceRegister(key, supplier);
        return true;
    }

    /** Bypasses freeze for runtime registrations. Previously selected instances are unaffected. */
    public synchronized void forceRegister(CubiKey key, Supplier<I> supplier) {
        implementations.put(Objects.requireNonNull(key), Objects.requireNonNull(supplier));
    }

    /**
     * Register under your implementation key and use {@code after(otherKey)} to take precedence over it.
     * Use the returned registry immediately. Retaining it or a registration builder for later use is not supported.
     * @throws IllegalStateException if this implementation registry is frozen
     */
    public synchronized OrderedEventRegistry<SelectionEvent> getSelectionEvent() {
        if (frozen) throw new IllegalStateException("Implementation registry is frozen");
        return selection;
    }

    public synchronized void freeze() {
        frozen = true;
    }

    /** The first registration is the fallback if nobody selects a key. */
    public CubiKey getDefaultKey() {
        SelectionEvent event = new SelectionEvent();
        selection.dispatch(event);
        if (event.getSelected() != null) return event.getSelected();
        synchronized (this) {
            if (implementations.isEmpty()) throw new IllegalStateException("No implementations registered");
            return implementations.firstEntry().getKey();
        }
    }

    public I getDefault() {
        return getFrom(getDefaultKey());
    }

    public I getFrom(CubiKey key) {
        Supplier<I> supplier;
        synchronized (this) {
            supplier = implementations.get(key);
        }
        if (supplier == null) throw new IllegalArgumentException("Unknown implementation: " + key);
        return supplier.get();
    }
}
