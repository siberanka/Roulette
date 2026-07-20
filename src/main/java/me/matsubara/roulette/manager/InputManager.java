package me.matsubara.roulette.manager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.matsubara.roulette.RoulettePlugin;
import me.matsubara.roulette.file.Config;
import me.matsubara.roulette.file.Messages;
import me.matsubara.roulette.game.Game;
import me.matsubara.roulette.util.PluginUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;

public final class InputManager implements Listener {

    private final RoulettePlugin plugin;
    private final Map<UUID, InputType> players;

    public InputManager(RoulettePlugin plugin) {
        this.plugin = plugin;
        this.plugin.getServer().getPluginManager().registerEvents(this, plugin);
        this.players = new ConcurrentHashMap<>();
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onAsyncPlayerChat(@NotNull AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        InputType type = players.get(player.getUniqueId());
        if (type == null) return;

        String message = ChatColor.stripColor(event.getMessage());
        if (message == null) return;
        if (message.length() > 512) message = message.substring(0, 512);
        String input = message;
        event.setCancelled(true);
        plugin.getServer().getScheduler().runTask(plugin, () -> handleInput(player, type, input));
    }

    private void handleInput(@NotNull Player player, @NotNull InputType type, @NotNull String message) {
        if (plugin.isShuttingDown() || !player.isOnline() || !player.hasMetadata("rouletteEditing")) return;

        Messages messages = plugin.getMessages();
        GameManager gameManager = plugin.getGameManager();

        if (message.equalsIgnoreCase(Config.CANCEL_WORD.asString())) {
            messages.send(player, Messages.Message.REQUEST_CANCELLED);
            remove(player);
            return;
        }

        Game game = gameManager.getGame(player.getMetadata("rouletteEditing").get(0).asString());
        if (game == null) {
            remove(player);
            return;
        }

        if (type == InputType.ACCOUNT_NAME) {
            if (isInvalidPlayerName(player, message)) return;

            @SuppressWarnings("deprecation") OfflinePlayer target = Bukkit.getOfflinePlayer(ChatColor.stripColor(message));
            if (target.hasPlayedBefore()) {
                game.setAccountGiveTo(target.getUniqueId());

                messages.send(player, Messages.Message.ACCOUNT);
                gameManager.save(game);
            } else {
                messages.send(player, Messages.Message.UNKNOWN_ACCOUNT);
            }
        } else if (type == InputType.CROUPIER_NAME) {
            if (isInvalidPlayerName(player, message)) return;

            // Limited to 16 characters.
            String name = PluginUtils.translate(message);
            if (name.length() > 16) name = name.substring(0, 16);

            // Team shouldn't be null since we created it @onEnable().
            if (game.getNPCName() != null) {
                plugin.getHideTeam().removeEntry(game.getNPCName());
            }

            String texture = game.getNPCTexture();
            String signature = game.getNPCSignature();

            game.setNPC(name, texture, signature);
            messages.send(player, Messages.Message.NPC_RENAMED);
            gameManager.save(game);
        } else {
            if (!isValidTextureUrl(message)) {
                messages.send(player, Messages.Message.REQUEST_INVALID);
                remove(player);
                return;
            }

            try {
                plugin.getPool().execute(() -> fetchTexture(message, game, player));
            } catch (RejectedExecutionException exception) {
                messages.send(player, Messages.Message.REQUEST_INVALID);
                plugin.getLogger().warning("Texture request rejected because the worker queue is full.");
            }
        }

        remove(player);
    }

    private void fetchTexture(@NotNull String sourceUrl, @NotNull Game game, @NotNull Player player) {
        HttpURLConnection connection = null;
        try {
            URL target = URI.create("https://api.mineskin.org/generate/url").toURL();
            connection = (HttpURLConnection) target.openConnection();
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setConnectTimeout(3_000);
            connection.setReadTimeout(20_000);
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");

            byte[] request = ("url=" + URLEncoder.encode(sourceUrl, StandardCharsets.UTF_8))
                    .getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(request.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(request);
            }

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) throw new IOException("MineSkin HTTP " + connection.getResponseCode());
            byte[] response;
            try (InputStream input = connection.getInputStream()) {
                response = input.readNBytes(1_048_577);
            }
            if (response.length > 1_048_576) throw new IOException("MineSkin response exceeded 1 MiB");

            JsonObject textureObject = JsonParser.parseString(new String(response, StandardCharsets.UTF_8))
                    .getAsJsonObject()
                    .getAsJsonObject("data")
                    .getAsJsonObject("texture");
            String texture = textureObject.get("value").getAsString();
            String signature = textureObject.get("signature").getAsString();
            if (texture.length() > 16_384 || signature.length() > 16_384) throw new IOException("MineSkin payload fields were oversized");

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (plugin.isShuttingDown() || plugin.getGameManager().getGame(game.getName()) != game) return;
                String name = game.getNPCName() == null ? "" : game.getNPCName();
                game.setNPC(name, texture, signature);
                plugin.getMessages().send(player, Messages.Message.NPC_TEXTURIZED);
                plugin.getGameManager().save(game);
            });
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().log(java.util.logging.Level.WARNING,
                    "MineSkin request failed safely.",
                    exception);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) plugin.getMessages().send(player, Messages.Message.REQUEST_INVALID);
            });
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private boolean isValidTextureUrl(@NotNull String value) {
        if (value.length() > 512) return false;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && uri.getUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && !host.equalsIgnoreCase("localhost")
                    && !host.endsWith(".local");
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean isInvalidPlayerName(Player player, @NotNull String message) {
        if (message.matches("\\w{3,16}")) return false;

        plugin.getMessages().send(player, Messages.Message.REQUEST_INVALID);
        remove(player);
        return true;
    }

    public void newInput(@NotNull Player player, InputType type, @NotNull Game game) {
        players.put(player.getUniqueId(), type);
        player.setMetadata("rouletteEditing", new FixedMetadataValue(plugin, game.getName()));
    }

    public void remove(@NotNull Player player) {
        players.remove(player.getUniqueId());
        player.removeMetadata("rouletteEditing", plugin);
    }

    public enum InputType {
        ACCOUNT_NAME,
        CROUPIER_NAME,
        CROUPIER_TEXTURE
    }
}
