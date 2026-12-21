/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Copyright © 2026 Cubicake.
 * This file is part of RaycastedAntiESP.
 * RaycastedAntiESP is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License v3.0 only, which can be accessed at https://www.gnu.org/licenses/agpl-3.0.html.
 * See README.md for warranty disclaimer and further information.
 */

package games.cubi.utils.events;

import java.util.Set;

/**
 * Uses the same ordering rules as {@link OrderedEventRegistry}. Conditional handlers check
 * cancellation when reached. Unconditional handlers always run.
 */
public final class OrderedCancellableEventRegistry<E extends CancellableEvent> extends CancellableEventRegistry<E> {
    public OrderedCancellableEventRegistry() {
        super(true);
    }

    /** Stage a conditional handler. Call RegistrationBuilder.register() to publish it. */
    public RegistrationBuilder addHandler(CubiKey key, CancellableEventHandler<E> handler) {
        return stage(key, handler);
    }

    public void registerFirst(CubiKey key, CancellableEventHandler<E> handler) {
        registerUnconditionalFirst(key, handler);
    }

    public void registerLast(CubiKey key, CancellableEventHandler<E> handler) {
        registerConditional(key, handler);
    }

    /** Explicit dependencies take precedence over first placement. */
    public void registerUnconditionalFirst(CubiKey key, BaseEventHandler<E> handler) {
        registerOrdered(key, handler, Set.of(), Set.of(), true);
    }

    public void registerUnconditionalLast(CubiKey key, BaseEventHandler<E> handler) {
        registerUnconditional(key, handler);
    }

    public RegistrationBuilder addUnconditionalHandler(CubiKey key, BaseEventHandler<E> handler) {
        return stage(key, handler);
    }
}
