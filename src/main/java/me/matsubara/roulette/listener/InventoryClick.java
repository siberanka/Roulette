package me.matsubara.roulette.listener;

import com.cryptomorin.xseries.XSound;
import me.matsubara.roulette.RoulettePlugin;
import me.matsubara.roulette.file.Config;
import me.matsubara.roulette.gui.CroupierGUI;
import me.matsubara.roulette.gui.RouletteGUI;
import me.matsubara.roulette.logging.ErrorReporter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

import static me.matsubara.roulette.security.InteractionGuard.Channel.GUI;

public final class InventoryClick implements Listener {

    private final RoulettePlugin plugin;

    public InventoryClick(RoulettePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(@NotNull InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!(holder instanceof RouletteGUI)) return;
        // Never synthesize a click from a drag. One drag can cover both inventories and
        // historically caused the same logical action to be processed more than once.
        event.setCancelled(true);
        if (holder instanceof RouletteGUI gui) gui.protectContents();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(@NotNull InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        if (!(holder instanceof RouletteGUI gui)) return;

        event.setCancelled(true);
        event.setResult(Event.Result.DENY);

        if (plugin.isShuttingDown()
                || !plugin.getGuiSessionRegistry().isCurrent(player, gui)
                || gui.getInventory() != top) {
            gui.invalidate();
            closeIfStillViewing(player, gui);
            return;
        }

        gui.protectContents();

        if (purgeLeakedMenuItems(player, gui)) {
            plugin.getLogger().warning("Removed leaked Roulette menu items from " + player.getName() + "'s inventory.");
            plugin.getServer().getScheduler().runTask(plugin, player::updateInventory);
            return;
        }

        if (!plugin.getInteractionGuard().tryAcquire(player.getUniqueId(), GUI, Duration.ofMillis(75L))) return;

        // Fail closed for the player's inventory, number-key swaps, double clicks, drops,
        // and clicks outside the top inventory.
        Inventory clicked = event.getClickedInventory();
        int rawSlot = event.getRawSlot();
        if (clicked != top || rawSlot < 0 || rawSlot >= top.getSize() || !isSupportedClick(gui, event.getClick())) {
            plugin.getServer().getScheduler().runTask(plugin, player::updateInventory);
            return;
        }

        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && !cursor.getType().isAir()) {
            // A menu action and a real cursor item must never share one transaction.
            plugin.getServer().getScheduler().runTask(plugin, player::updateInventory);
            return;
        }

        // Re-read the authoritative server-side slot instead of trusting the event snapshot.
        ItemStack item = top.getItem(rawSlot);
        if (item == null || !item.hasItemMeta()) return;
        if (!item.equals(event.getCurrentItem())) {
            gui.invalidate();
            plugin.getGuiSessionRegistry().close(player, gui);
            closeIfStillViewing(player, gui);
            plugin.getLogger().warning("Closed a desynchronized Roulette menu for " + player.getName() + '.');
            return;
        }

        // Handle.
        try {
            XSound.play(Config.SOUND_CLICK.asString(), temp -> temp.forPlayers(player).play());
            gui.handle(event);
            if (plugin.getGuiSessionRegistry().isCurrent(player, gui)) gui.protectContents();
        } catch (Exception | LinkageError throwable) {
            gui.invalidate();
            plugin.getGuiSessionRegistry().close(player, gui);
            closeIfStillViewing(player, gui);
            ErrorReporter.report("Menu action failed safely (menu=" + gui.getClass().getSimpleName()
                    + ", player=" + player.getUniqueId() + ", slot=" + rawSlot + ").", throwable);
        }
    }

    private void closeIfStillViewing(@NotNull Player player, @NotNull RouletteGUI gui) {
        if (plugin.isShuttingDown()) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() == gui) player.closeInventory();
        });
    }

    private boolean isSupportedClick(@NotNull RouletteGUI gui, @NotNull ClickType click) {
        return click == ClickType.LEFT
                || click == ClickType.RIGHT
                || click == ClickType.SHIFT_LEFT
                || click == ClickType.SHIFT_RIGHT
                || (click == ClickType.MIDDLE && gui instanceof CroupierGUI);
    }

    private boolean purgeLeakedMenuItems(@NotNull Player player, @NotNull RouletteGUI gui) {
        boolean removed = false;
        if (gui.isProtectedItem(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
            removed = true;
        }

        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (!gui.isProtectedItem(inventory.getItem(slot))) continue;
            inventory.setItem(slot, null);
            removed = true;
        }
        return removed;
    }
}
