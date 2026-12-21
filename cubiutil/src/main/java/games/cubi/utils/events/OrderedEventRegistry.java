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
 * Dispatches non-cancellable events. For cancellable events use {@link OrderedCancellableEventRegistry}.
 * Orders handlers by before/after dependencies, including references to keys registered later.
 * Among ready handlers, first registrations run newest first and last registrations oldest first.
 * A registration that introduces a cycle fails without changing the active handlers.
 */
public final class OrderedEventRegistry<E extends Event> extends EventRegistry<E> {
    public OrderedEventRegistry() {
        super(true);
    }

    /** Stage dependencies, then call RegistrationBuilder.register() to publish the handler. */
    public RegistrationBuilder addHandler(CubiKey key, BaseEventHandler<E> handler) {
        return stage(key, handler);
    }

    public void registerFirst(CubiKey key, BaseEventHandler<E> handler) {
        registerOrdered(key, handler, Set.of(), Set.of(), true);
    }

    public void registerLast(CubiKey key, BaseEventHandler<E> handler) {
        registerUnconditional(key, handler);
    }
}
