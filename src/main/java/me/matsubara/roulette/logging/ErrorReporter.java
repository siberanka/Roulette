package me.matsubara.roulette.logging;

import me.matsubara.roulette.RoulettePlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Writes Roulette warnings and failures to a bounded, rotating error.log without
 * keeping an open file handle. Uncaught scheduler failures are captured when their
 * stack trace originates from the Roulette package.
 */
public final class ErrorReporter extends Handler implements AutoCloseable {

    private static final String PACKAGE_PREFIX = "me.matsubara.roulette.";
    private static final long MEBIBYTE = 1024L * 1024L;
    private static final int MAX_MESSAGE_CHARS = 32_768;
    private static final int MAX_STACK_CHARS = 262_144;
    private static volatile ErrorReporter active;

    private final RoulettePlugin plugin;
    private final Logger pluginLogger;
    private final Logger serverLogger;
    private final Path logFile;
    private volatile long maxBytes;
    private volatile int retainedFiles;
    private volatile boolean captureWarnings;
    private volatile boolean closed;
    private LogRecord lastRecord;

    private ErrorReporter(@NotNull RoulettePlugin plugin,
                          @NotNull Path dataFolder,
                          long maxBytes,
                          int retainedFiles,
                          boolean captureWarnings) {
        this.plugin = plugin;
        this.pluginLogger = plugin.getLogger();
        this.serverLogger = plugin.getServer().getLogger();
        this.logFile = dataFolder.resolve("error.log");
        this.maxBytes = Math.max(64L * 1024L, maxBytes);
        this.retainedFiles = Math.max(1, Math.min(10, retainedFiles));
        this.captureWarnings = captureWarnings;
        setLevel(captureWarnings ? Level.WARNING : Level.SEVERE);
    }

    public static @NotNull ErrorReporter install(@NotNull RoulettePlugin plugin) {
        long configuredMiB = plugin.getConfig().getLong("error-logging.max-size-mb", 5L);
        long maxMiB = Math.max(1L, Math.min(100L, configuredMiB));
        int retained = plugin.getConfig().getInt("error-logging.retained-files", 3);
        boolean warnings = plugin.getConfig().getBoolean("error-logging.capture-warnings", true);

        ErrorReporter previous = active;
        if (previous != null) previous.close();

        ErrorReporter reporter = new ErrorReporter(
                plugin,
                plugin.getDataFolder().toPath(),
                maxMiB * MEBIBYTE,
                retained,
                warnings);
        active = reporter;
        reporter.pluginLogger.addHandler(reporter);
        if (reporter.serverLogger != reporter.pluginLogger) reporter.serverLogger.addHandler(reporter);
        reporter.writeEntry(Level.INFO,
                "Error log initialized (plugin=" + plugin.getDescription().getVersion()
                        + ", server=" + plugin.getServer().getVersion()
                        + ", java=" + System.getProperty("java.version")
                        + ", max-size-mb=" + maxMiB
                        + ", retained-files=" + reporter.retainedFiles + ").",
                null,
                plugin.getName());
        return reporter;
    }

    public synchronized void reloadConfiguration() {
        long configuredMiB = plugin.getConfig().getLong("error-logging.max-size-mb", 5L);
        long maxMiB = Math.max(1L, Math.min(100L, configuredMiB));
        maxBytes = maxMiB * MEBIBYTE;
        retainedFiles = Math.max(1, Math.min(10,
                plugin.getConfig().getInt("error-logging.retained-files", 3)));
        captureWarnings = plugin.getConfig().getBoolean("error-logging.capture-warnings", true);
        setLevel(captureWarnings ? Level.WARNING : Level.SEVERE);
    }

    /** Records a plugin-owned failure and mirrors it to the normal server console. */
    public static void report(@NotNull String context, @NotNull Throwable throwable) {
        ErrorReporter reporter = active;
        if (reporter != null && !reporter.closed) {
            reporter.pluginLogger.log(Level.SEVERE, sanitize(context), throwable);
            return;
        }
        Logger.getLogger("Roulette").log(Level.SEVERE, sanitize(context), throwable);
    }

    @Override
    public synchronized void publish(@Nullable LogRecord record) {
        if (closed || record == null || !isLoggable(record) || record == lastRecord) return;
        if (!belongsToRoulette(record)) return;
        lastRecord = record;
        writeEntry(record.getLevel(), record.getMessage(), record.getThrown(), record.getLoggerName());
    }

    private boolean belongsToRoulette(@NotNull LogRecord record) {
        String loggerName = Objects.toString(record.getLoggerName(), "");
        if (loggerName.equalsIgnoreCase(plugin.getName())
                || loggerName.toLowerCase(Locale.ROOT).contains("roulette")) return true;

        Throwable throwable = record.getThrown();
        while (throwable != null) {
            for (StackTraceElement element : throwable.getStackTrace()) {
                if (element.getClassName().startsWith(PACKAGE_PREFIX)) return true;
            }
            throwable = throwable.getCause();
        }
        return false;
    }

    private synchronized void writeEntry(@NotNull Level level,
                                         @Nullable String message,
                                         @Nullable Throwable throwable,
                                         @Nullable String loggerName) {
        if (closed) return;
        StringBuilder entry = new StringBuilder(512)
                .append('[').append(Instant.now()).append("] [")
                .append(level.getName()).append("] [thread=")
                .append(sanitize(Thread.currentThread().getName())).append("] [logger=")
                .append(sanitize(Objects.toString(loggerName, "Roulette"))).append("] ")
                .append(sanitize(limit(Objects.toString(message, "No message supplied."), MAX_MESSAGE_CHARS)))
                .append(System.lineSeparator());

        if (throwable != null) {
            entry.append(sanitize(boundedStackTrace(throwable))).append(System.lineSeparator());
        }

        try {
            byte[] bytes = boundedBytes(entry.toString());
            appendBounded(logFile, bytes, maxBytes, retainedFiles);
        } catch (Exception exception) {
            // Do not route logger I/O failures back into the logger and recurse forever.
            System.err.println("[Roulette] Could not write error.log: " + exception.getMessage());
        }
    }

    private byte @NotNull [] boundedBytes(@NotNull String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) return bytes;

        String suffix = System.lineSeparator() + "[Roulette] Entry truncated to respect error.log size limit."
                + System.lineSeparator();
        int low = 0;
        int high = value.length();
        byte[] best = suffix.getBytes(StandardCharsets.UTF_8);
        while (low <= high) {
            int middle = (low + high) >>> 1;
            byte[] candidate = (value.substring(0, middle) + suffix).getBytes(StandardCharsets.UTF_8);
            if (candidate.length <= maxBytes) {
                best = candidate;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return best;
    }

    static void appendBounded(@NotNull Path logFile, byte @NotNull [] bytes, long maxBytes, int retainedFiles)
            throws Exception {
        Files.createDirectories(logFile.toAbsolutePath().normalize().getParent());
        if (Files.isSymbolicLink(logFile)) {
            throw new SecurityException("Refusing to write error.log through a symbolic link.");
        }
        long boundedSize = Math.max(1L, maxBytes);
        byte[] bounded = bytes.length <= boundedSize
                ? bytes
                : java.util.Arrays.copyOf(bytes, (int) Math.min(Integer.MAX_VALUE, boundedSize));
        long currentSize = Files.exists(logFile) ? Files.size(logFile) : 0L;
        if (currentSize > 0L && currentSize + bounded.length > boundedSize) {
            rotate(logFile, retainedFiles);
        }
        Files.write(logFile, bounded, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void rotate(@NotNull Path logFile, int retainedFiles) throws Exception {
        int retained = Math.max(1, retainedFiles);
        Path oldest = backup(logFile, retained);
        Files.deleteIfExists(oldest);
        for (int index = retained - 1; index >= 1; index--) {
            Path source = backup(logFile, index);
            if (Files.exists(source)) {
                Files.move(source, backup(logFile, index + 1), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        if (Files.exists(logFile)) {
            Files.move(logFile, backup(logFile, 1), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static @NotNull Path backup(@NotNull Path logFile, int index) {
        return logFile.resolveSibling("error." + index + ".log");
    }

    private static @NotNull String sanitize(@NotNull String value) {
        StringBuilder clean = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '\n' || character == '\t' || character >= 0x20) clean.append(character);
        }
        return clean.toString().replace("\u001B", "");
    }

    private static @NotNull String limit(@NotNull String value, int maximum) {
        if (value.length() <= maximum) return value;
        return value.substring(0, maximum) + "... [truncated]";
    }

    static @NotNull String boundedStackTrace(@NotNull Throwable throwable) {
        LimitedWriter stack = new LimitedWriter(MAX_STACK_CHARS);
        throwable.printStackTrace(new PrintWriter(stack));
        return stack.toString();
    }

    private static final class LimitedWriter extends Writer {

        private final StringBuilder value;
        private final int maximum;

        private LimitedWriter(int maximum) {
            this.maximum = maximum;
            this.value = new StringBuilder(Math.min(2_048, maximum));
        }

        @Override
        public void write(char[] characters, int offset, int length) {
            if (value.length() >= maximum || length <= 0) return;
            int accepted = Math.min(length, maximum - value.length());
            value.append(characters, offset, accepted);
        }

        @Override
        public void write(String text, int offset, int length) {
            if (value.length() >= maximum || length <= 0) return;
            int accepted = Math.min(length, maximum - value.length());
            value.append(text, offset, offset + accepted);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }

        @Override
        public String toString() {
            if (value.length() < maximum) return value.toString();
            return value + System.lineSeparator() + "[stack trace truncated]";
        }
    }

    @Override
    public void flush() {
        // Each entry is appended and closed immediately.
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        writeEntry(Level.INFO, "Error log closed cleanly.", null, plugin.getName());
        closed = true;
        pluginLogger.removeHandler(this);
        if (serverLogger != pluginLogger) serverLogger.removeHandler(this);
        if (active == this) active = null;
    }
}
