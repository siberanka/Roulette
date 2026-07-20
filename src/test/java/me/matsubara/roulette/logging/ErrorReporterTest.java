package me.matsubara.roulette.logging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorReporterTest {

    Path directory;

    @BeforeEach
    void createWorkspaceTempDirectory() throws Exception {
        directory = Path.of("target", "test-error-log-" + UUID.randomUUID()).toAbsolutePath().normalize();
        Files.createDirectories(directory);
    }

    @AfterEach
    void removeWorkspaceTempDirectory() throws Exception {
        if (!Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }

    @Test
    void boundsPathologicalStackTraces() {
        RuntimeException failure = new RuntimeException("synthetic failure");
        StackTraceElement frame = new StackTraceElement(
                "me.matsubara.roulette.TestComponent",
                "repeat",
                "TestComponent.java",
                42);
        StackTraceElement[] frames = new StackTraceElement[50_000];
        Arrays.fill(frames, frame);
        failure.setStackTrace(frames);

        String trace = ErrorReporter.boundedStackTrace(failure);

        assertTrue(trace.length() <= 262_200, "diagnostic stack trace must remain bounded");
        assertTrue(trace.contains("stack trace truncated"));
    }

    @Test
    void rotatesAndKeepsFilesWithinTheConfiguredLimit() throws Exception {
        Path active = directory.resolve("error.log");
        byte[] record = "detailed-failure-record".getBytes(StandardCharsets.UTF_8);

        for (int index = 0; index < 12; index++) {
            ErrorReporter.appendBounded(active, record, 32L, 2);
        }

        assertTrue(Files.exists(active));
        assertTrue(Files.exists(directory.resolve("error.1.log")));
        assertTrue(Files.exists(directory.resolve("error.2.log")));
        assertFalse(Files.exists(directory.resolve("error.3.log")));
        assertTrue(Files.size(active) <= 32L);
        assertTrue(Files.size(directory.resolve("error.1.log")) <= 32L);
    }
}
