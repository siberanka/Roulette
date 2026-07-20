package me.matsubara.roulette.gui;

import me.matsubara.roulette.RoulettePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps exactly one authoritative Roulette menu session per player. */
public final class GuiSessionRegistry {

    private final RoulettePlugin plugin;
    private final ConcurrentHashMap<UUID, RouletteGUI> sessions = new ConcurrentHashMap<>();

    public GuiSessionRegistry(RoulettePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(@NotNull Player player, @NotNull RouletteGUI gui, @NotNull Inventory inventory) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Roulette menus must be opened on the server thread.");
        }
        if (plugin.isShuttingDown() || !player.isOnline()) {
            gui.invalidate();
            return;
        }

        RouletteGUI previous = sessions.put(player.getUniqueId(), gui);
        if (previous != null && previous != gui) previous.invalidate();

        try {
            player.openInventory(inventory);
        } catch (RuntimeException | LinkageError exception) {
            sessions.remove(player.getUniqueId(), gui);
            gui.invalidate();
            me.matsubara.roulette.logging.ErrorReporter.report(
                    "The " + gui.getClass().getSimpleName() + " menu could not be opened for " + player.getName() + '.',
                    exception);
        }
    }

    public boolean isCurrent(@NotNull Player player, @NotNull RouletteGUI gui) {
        return gui.isActive() && sessions.get(player.getUniqueId()) == gui;
    }

    public boolean owns(@NotNull Player player, @NotNull RouletteGUI gui) {
        return sessions.get(player.getUniqueId()) == gui;
    }

    public void close(@NotNull Player player, @NotNull RouletteGUI gui) {
        sessions.remove(player.getUniqueId(), gui);
        gui.invalidate();
    }

    public void clear(@NotNull Player player) {
        RouletteGUI gui = sessions.remove(player.getUniqueId());
        if (gui != null) gui.invalidate();
    }

    public void clear() {
        sessions.values().forEach(RouletteGUI::invalidate);
        sessions.clear();
    }
}
