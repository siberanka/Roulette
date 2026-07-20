package me.matsubara.roulette.security;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RisingEdgeGateTest {

    @Test
    void firesOnceUntilInputIsReleased() {
        RisingEdgeGate gate = new RisingEdgeGate();
        UUID player = UUID.randomUUID();

        assertTrue(gate.trigger(player, true));
        assertFalse(gate.trigger(player, true));
        assertFalse(gate.trigger(player, true));
        assertFalse(gate.trigger(player, false));
        assertTrue(gate.trigger(player, true));
    }

    @Test
    void tracksPlayersIndependentlyAndCanBeCleared() {
        RisingEdgeGate gate = new RisingEdgeGate();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertTrue(gate.trigger(first, true));
        assertTrue(gate.trigger(second, true));
        assertFalse(gate.trigger(first, true));

        gate.clear(first);
        assertTrue(gate.trigger(first, true));
        assertFalse(gate.trigger(second, true));
    }
}
