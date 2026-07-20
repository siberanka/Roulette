package me.matsubara.roulette.security;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Server-side rate limits and transaction locks for client-triggered actions.
 * Client packet timing is never trusted as proof that an action is legitimate.
 */
public final class InteractionGuard {

    private final ConcurrentHashMap<RateKey, Long> nextAllowed = new ConcurrentHashMap<>();
    private final Set<LockKey> locks = ConcurrentHashMap.newKeySet();

    public boolean tryAcquire(@NotNull UUID playerId, @NotNull Channel channel, @NotNull Duration interval) {
        long now = System.nanoTime();
        long waitNanos = Math.max(0L, interval.toNanos());
        RateKey key = new RateKey(playerId, channel);
        AtomicBoolean allowed = new AtomicBoolean();

        nextAllowed.compute(key, (ignored, previous) -> {
            if (previous != null && previous > now) return previous;
            allowed.set(true);
            return now + waitNanos;
        });
        return allowed.get();
    }

    public boolean tryLock(@NotNull UUID playerId, @NotNull Operation operation) {
        return locks.add(new LockKey(playerId, operation));
    }

    public void unlock(@NotNull UUID playerId, @NotNull Operation operation) {
        locks.remove(new LockKey(playerId, operation));
    }

    public void clear(@NotNull UUID playerId) {
        nextAllowed.keySet().removeIf(key -> key.playerId().equals(playerId));
        locks.removeIf(key -> key.playerId().equals(playerId));
    }

    public void clear() {
        nextAllowed.clear();
        locks.clear();
    }

    public enum Channel {
        COMMAND,
        GUI,
        ENTITY_PACKET,
        NPC_EDITOR,
        VEHICLE_PACKET
    }

    public enum Operation {
        BET_TRANSACTION,
        JOIN_GAME,
        REFUND,
        LEAVE_GAME
    }

    private record RateKey(UUID playerId, Channel channel) {
    }

    private record LockKey(UUID playerId, Operation operation) {
    }
}
