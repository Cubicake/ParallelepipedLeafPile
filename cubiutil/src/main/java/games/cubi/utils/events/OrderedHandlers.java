/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Copyright © 2026 Cubicake.
 * This file is part of RaycastedAntiESP.
 * RaycastedAntiESP is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License v3.0 only, which can be accessed at https://www.gnu.org/licenses/agpl-3.0.html.
 * See README.md for warranty disclaimer and further information.
 */

package games.cubi.utils.events;

import games.cubi.utils.events.EventRegistry.BaseEventHandler;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Mutable ordering metadata, accessed only under the owning registry's lock. */
final class OrderedHandlers<E extends Event> {
    private record RegistrationNode<E extends Event>(
            CubiKey key,
            BaseEventHandler<E> handler,
            Set<CubiKey> before,
            Set<CubiKey> after,
            long sequence
    ) {}

    private Map<CubiKey, RegistrationNode<E>> registrations = new HashMap<>();
    private long nextFirst = -1;
    private long nextLast = 0;

    BaseEventHandler<E>[] add(CubiKey key, BaseEventHandler<E> handler, Set<CubiKey> before, Set<CubiKey> after, boolean first) {
        if (registrations.containsKey(key)) {
            throw new IllegalStateException("Handler key is already registered: " + key);
        }
        HashMap<CubiKey, RegistrationNode<E>> candidate = new HashMap<>(registrations);
        candidate.put(key, new RegistrationNode<>(key, handler, Set.copyOf(before), Set.copyOf(after), first ? nextFirst : nextLast));
        // A cycle leaves both the previous order and the registration metadata intact.
        BaseEventHandler<E>[] handlers = buildHandlers(candidate);
        registrations = candidate;
        if (first) nextFirst--; else nextLast++;
        return handlers;
    }

    BaseEventHandler<E>[] remove(CubiKey key, BaseEventHandler<E>[] current) {
        if (registrations.remove(key) == null) return current;
        return buildHandlers(registrations);
    }

    /**
     * Performs a stable Kahn topological sort. Edges whose other endpoint is not currently registered
     * are ignored for this rebuild but remain stored in their registration node for future rebuilds.
     */
    @SuppressWarnings("unchecked")
    private BaseEventHandler<E>[] buildHandlers(Map<CubiKey, RegistrationNode<E>> registrationNodes) {
        if (registrationNodes.isEmpty()) {
            return null;
        }

        // Build an adjacency list and incoming-edge count for every currently registered key.
        Object2IntOpenHashMap<CubiKey> incomingEdges = new Object2IntOpenHashMap<>(registrationNodes.size());
        Map<CubiKey, Set<CubiKey>> outgoingEdges = new Object2ObjectOpenHashMap<>(registrationNodes.size());
        for (CubiKey key : registrationNodes.keySet()) {
            incomingEdges.put(key, 0);
            outgoingEdges.put(key, new HashSet<>());
        }

        for (RegistrationNode<E> node : registrationNodes.values()) {
            for (CubiKey before : node.before) {
                if (registrationNodes.containsKey(before)) {
                    addEdge(node.key, before, outgoingEdges, incomingEdges);
                }
            }
            for (CubiKey after : node.after) {
                if (registrationNodes.containsKey(after)) {
                    addEdge(after, node.key, outgoingEdges, incomingEdges);
                }
            }
        }

        // Sequence order makes the result deterministic whenever multiple nodes are ready at once.
        PriorityQueue<RegistrationNode<E>> ready = new PriorityQueue<>(Comparator.comparingLong(RegistrationNode::sequence));
        for (RegistrationNode<E> node : registrationNodes.values()) {
            if (incomingEdges.getInt(node.key) == 0) {
                ready.add(node);
            }
        }

        // Repeatedly emit an unconstrained node and release nodes that depended on it.
        List<BaseEventHandler<E>> sortedNormalHandlers = new ArrayList<>(registrationNodes.size());
        while (!ready.isEmpty()) {
            RegistrationNode<E> node = ready.remove();
            sortedNormalHandlers.add(node.handler);

            for (CubiKey target : outgoingEdges.get(node.key)) {
                int remainingEdges = incomingEdges.merge(target, -1, Integer::sum);
                if (remainingEdges == 0) {
                    ready.add(registrationNodes.get(target));
                }
            }
        }

        // Any remaining nodes are part of a cycle or downstream from one, so no complete order exists.
        if (sortedNormalHandlers.size() != registrationNodes.size()) {
            List<CubiKey> blockedKeys = incomingEdges.object2IntEntrySet().stream()
                    .filter(entry -> entry.getIntValue() > 0)
                    .map(Map.Entry::getKey)
                    .sorted(Comparator.comparing(CubiKey::toString))
                    .toList();
            throw new IllegalStateException("Cyclic event handler ordering prevents registration of: " + blockedKeys);
        }

        return sortedNormalHandlers.toArray(BaseEventHandler[]::new);
    }

    // Sets are used for outgoing edges so repeated before/after declarations do not double-count an edge.
    private static void addEdge(CubiKey from, CubiKey to,
            Map<CubiKey, Set<CubiKey>> outgoingEdges, Object2IntOpenHashMap<CubiKey> incomingEdges) {

        if (outgoingEdges.get(from).add(to)) {
            incomingEdges.merge(to, 1, Integer::sum);
        }
    }

}
