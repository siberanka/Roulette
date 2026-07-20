package me.matsubara.roulette.security;

import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Allows an action once per press, and rearms only after the input is released. */
public final class RisingEdgeGate {

    private final Set<UUID> pressed = ConcurrentHashMap.newKeySet();

    public boolean trigger(@NotNull UUID playerId, boolean active) {
        if (!active) {
            pressed.remove(playerId);
            return false;
        }
        return pressed.add(playerId);
    }

    public void clear(@NotNull UUID playerId) {
        pressed.remove(playerId);
    }

    public void clear() {
        pressed.clear();
    }
}
