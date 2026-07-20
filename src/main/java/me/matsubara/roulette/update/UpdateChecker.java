package me.matsubara.roulette.update;

import me.matsubara.roulette.RoulettePlugin;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateChecker implements Listener {

    private static final int MAX_RESPONSE_BYTES = 256 * 1024;
    private static final long TICKS_PER_HOUR = 72_000L;

    private final RoulettePlugin plugin;
    private final AtomicBoolean checking = new AtomicBoolean();
    private volatile @Nullable Release latestRelease;
    private volatile @Nullable String announcedTag;
    private @Nullable BukkitTask task;

    public UpdateChecker(@NotNull RoulettePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getConfig().getBoolean("update-checker.enabled", true)) return;

        String repository = plugin.getConfig().getString("update-checker.repository", "siberanka/Roulette");
        if (!GitHubReleasePayload.isValidRepository(repository)) {
            plugin.getLogger().warning("Update checker disabled: invalid GitHub repository name.");
            return;
        }

        long hours = Math.max(1L, plugin.getConfig().getLong("update-checker.interval-hours", 6L));
        long period;
        try {
            period = Math.multiplyExact(hours, TICKS_PER_HOUR);
        } catch (ArithmeticException ignored) {
            period = 24L * TICKS_PER_HOUR;
        }
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::checkNow, 40L, period);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        checking.set(false);
    }

    public void checkNow() {
        if (plugin.isShuttingDown() || !checking.compareAndSet(false, true)) return;
        String repository = plugin.getConfig().getString("update-checker.repository", "siberanka/Roulette");
        if (!GitHubReleasePayload.isValidRepository(repository)) {
            checking.set(false);
            return;
        }

        try {
            plugin.getPool().execute(() -> {
                try {
                    Release release = fetchLatest(repository);
                    if (release == null || plugin.isShuttingDown()) return;
                    plugin.getServer().getScheduler().runTask(plugin, () -> accept(release));
                } finally {
                    checking.set(false);
                }
            });
        } catch (RejectedExecutionException exception) {
            checking.set(false);
            plugin.getLogger().warning("Update check skipped because the worker queue is full.");
        }
    }

    private @Nullable Release fetchLatest(@NotNull String repository) {
        int configuredTimeout = plugin.getConfig().getInt("update-checker.timeout-seconds", 8);
        int timeoutSeconds = Math.max(3, Math.min(30, configuredTimeout));
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/" + repository + "/releases/latest"))
                .timeout(timeout)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "Roulette/" + plugin.getDescription().getVersion())
                .GET()
                .build();

        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) {
                    plugin.getLogger().warning("GitHub update check returned HTTP " + response.statusCode() + '.');
                    return null;
                }
                byte[] bytes = body.readNBytes(MAX_RESPONSE_BYTES + 1);
                if (bytes.length > MAX_RESPONSE_BYTES) {
                    plugin.getLogger().warning("GitHub update response exceeded the safe size limit.");
                    return null;
                }
                String tag = GitHubReleasePayload.parseTagName(new String(bytes, StandardCharsets.UTF_8));
                if (tag == null) {
                    plugin.getLogger().warning("GitHub update response did not contain a valid release tag.");
                    return null;
                }
                String encodedTag = URLEncoder.encode(tag, StandardCharsets.UTF_8).replace("+", "%20");
                return new Release(tag, "https://github.com/" + repository + "/releases/tag/" + encodedTag);
            }
        } catch (IOException exception) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "GitHub update check failed.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException exception) {
            plugin.getLogger().log(java.util.logging.Level.WARNING,
                    "GitHub update check was safely aborted.",
                    exception);
        }
        return null;
    }

    private void accept(@NotNull Release release) {
        if (plugin.isShuttingDown()) return;
        String current = plugin.getDescription().getVersion();
        if (!ReleaseVersion.isNewer(release.tag(), current)) {
            latestRelease = null;
            return;
        }

        latestRelease = release;
        if (!release.tag().equals(announcedTag)) {
            announcedTag = release.tag();
            plugin.getLogger().warning("A new Roulette release is available: " + release.tag() + " - " + release.url());
            if (plugin.getConfig().getBoolean("update-checker.notify-ops", true)) {
                plugin.getServer().getOnlinePlayers().stream()
                        .filter(this::canNotify)
                        .forEach(this::notifyPlayer);
            }
        }
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("update-checker.notify-ops", true)) return;
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && canNotify(player) && latestRelease != null) notifyPlayer(player);
        }, 40L);
    }

    private boolean canNotify(@NotNull Player player) {
        return player.isOp() || player.hasPermission("roulette.update");
    }

    private void notifyPlayer(@NotNull Player player) {
        Release release = latestRelease;
        if (release == null) return;
        player.sendMessage(ChatColor.GOLD + "[Roulette] " + ChatColor.YELLOW
                + "Yeni sürüm mevcut: " + ChatColor.WHITE + release.tag());
        player.sendMessage(ChatColor.GRAY + release.url());
    }

    private record Release(String tag, String url) {
    }
}
