package me.matsubara.roulette.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InteractionGuardTest {

    @Test
    void rateLimitsEachPlayerAndChannelIndependently() {
        InteractionGuard guard = new InteractionGuard();
        UUID player = UUID.randomUUID();

        assertTrue(guard.tryAcquire(player, InteractionGuard.Channel.GUI, Duration.ofSeconds(1)));
        assertFalse(guard.tryAcquire(player, InteractionGuard.Channel.GUI, Duration.ofSeconds(1)));
        assertTrue(guard.tryAcquire(player, InteractionGuard.Channel.COMMAND, Duration.ZERO));
    }

    @Test
    void transactionLockHasExactlyOneConcurrentWinner() throws InterruptedException {
        InteractionGuard guard = new InteractionGuard();
        UUID player = UUID.randomUUID();
        AtomicInteger winners = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(8);

        try {
            for (int index = 0; index < 32; index++) {
                workers.submit(() -> {
                    try {
                        start.await();
                        if (guard.tryLock(player, InteractionGuard.Operation.BET_TRANSACTION)) {
                            winners.incrementAndGet();
                        }
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            start.countDown();
        } finally {
            workers.shutdown();
            assertTrue(workers.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS));
        }

        assertEquals(1, winners.get());
        guard.unlock(player, InteractionGuard.Operation.BET_TRANSACTION);
        assertTrue(guard.tryLock(player, InteractionGuard.Operation.BET_TRANSACTION));
    }
}
