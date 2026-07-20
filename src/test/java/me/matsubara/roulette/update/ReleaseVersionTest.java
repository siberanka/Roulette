package me.matsubara.roulette.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseVersionTest {

    @Test
    void comparesSemanticAndLegacyFourPartVersions() {
        assertTrue(ReleaseVersion.isNewer("v3.3.0", "3.2.3.3"));
        assertTrue(ReleaseVersion.isNewer("3.3.1", "3.3.0"));
        assertFalse(ReleaseVersion.isNewer("3.3.0", "v3.3.0"));
        assertFalse(ReleaseVersion.isNewer("3.2.9", "3.3.0"));
    }

    @Test
    void stableReleaseWinsOverPrerelease() {
        assertTrue(ReleaseVersion.isNewer("3.3.0", "3.3.0-rc.1"));
        assertFalse(ReleaseVersion.isNewer("3.3.0-beta.2", "3.3.0"));
    }
}
