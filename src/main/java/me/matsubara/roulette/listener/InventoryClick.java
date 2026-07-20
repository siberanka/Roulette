package me.matsubara.roulette.listener;

import com.cryptomorin.xseries.XSound;
import me.matsubara.roulette.RoulettePlugin;
import me.matsubara.roulette.file.Config;
import me.matsubara.roulette.gui.RouletteGUI;
import org.bukkit.entity.Player;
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

    @EventHandler
    public void onInventoryDrag(@NotNull InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!(holder instanceof RouletteGUI)) return;
        // Never synthesize a click from a drag. One drag can cover both inventories and
        // historically caused the same logical action to be processed more than once.
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(@NotNull InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        if (!(holder instanceof RouletteGUI gui)) return;

        boolean cancelledByAnotherHandler = event.isCancelled();
        event.setCancelled(true);
        if (cancelledByAnotherHandler) return;

        if (plugin.isShuttingDown() || !gui.isActive() || gui.getInventory() != top) {
            gui.invalidate();
            plugin.getServer().getScheduler().runTask(plugin, player::closeInventory);
            return;
        }

        // Fail closed for the player's inventory, number-key swaps, double clicks, drops,
        // and clicks outside the top inventory.
        Inventory clicked = event.getClickedInventory();
        int rawSlot = event.getRawSlot();
        if (clicked != top || rawSlot < 0 || rawSlot >= top.getSize()) return;

        if (!plugin.getInteractionGuard().tryAcquire(player.getUniqueId(), GUI, Duration.ofMillis(75L))) return;

        // Re-read the authoritative server-side slot instead of trusting the event snapshot.
        ItemStack item = top.getItem(rawSlot);
        if (item == null || !item.hasItemMeta()) return;

        // Handle.
        event.setCurrentItem(item);
        XSound.play(Config.SOUND_CLICK.asString(), temp -> temp.forPlayers(player).play());
        gui.handle(event);
    }
}
