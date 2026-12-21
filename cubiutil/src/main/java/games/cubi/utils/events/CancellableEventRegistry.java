/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Copyright © 2026 Cubicake.
 * This file is part of RaycastedAntiESP.
 * RaycastedAntiESP is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License v3.0 only, which can be accessed at https://www.gnu.org/licenses/agpl-3.0.html.
 * See README.md for warranty disclaimer and further information.
 */

package games.cubi.utils.events;

/**
 * Note that if an event handler throws, the throwable will be propagated out of the event system
 * and prevent all future event handlers from receiving that specific event object. This is a deliberate
 * fast-fail design decision.
 */
public sealed class CancellableEventRegistry<E extends CancellableEvent> extends EventRegistry<E> permits OrderedCancellableEventRegistry {

    CancellableEventRegistry(boolean ordered) {
        super(ordered);
    }

    public CancellableEventRegistry() {
        this(false);
    }

    @Override
    boolean isAllowed(E event) {
        return !event.isCancelled();
    }

    public void registerConditional(CubiKey key, CancellableEventHandler<E> handler) {
        registerUnconditional(key, handler);
    }

    @FunctionalInterface
    public interface CancellableEventHandler<E extends CancellableEvent> extends BaseEventHandler<E> {
        default void handle(E event) {
            if (event.isCancelled()) return;
            actualHandler(event);
        }
        void actualHandler(E event);
    }
}
