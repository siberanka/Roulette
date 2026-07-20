package me.matsubara.roulette.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHubReleasePayloadTest {

    @Test
    void parsesAndUnescapesReleaseTag() {
        assertEquals("v3.3.0", GitHubReleasePayload.parseTagName("{\"tag_name\":\"v3.3.0\"}"));
        assertEquals("release/3.3.0", GitHubReleasePayload.parseTagName("{\"tag_name\":\"release\\/3.3.0\"}"));
        assertNull(GitHubReleasePayload.parseTagName("{\"name\":\"missing\"}"));
    }

    @Test
    void rejectsRepositoriesThatCouldRedirectTheRequest() {
        assertTrue(GitHubReleasePayload.isValidRepository("siberanka/Roulette"));
        assertFalse(GitHubReleasePayload.isValidRepository("https://example.com/repo"));
        assertFalse(GitHubReleasePayload.isValidRepository("owner/repo/extra"));
        assertFalse(GitHubReleasePayload.isValidRepository("owner/../repo"));
    }
}
