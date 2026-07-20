package me.matsubara.roulette.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;

/** Uses the supported Bukkit API shared by the Minecraft 1.21.x and 26.x baselines. */
public final class InventoryUpdate {

    private InventoryUpdate() {
    }

    public static void updateInventory(@NotNull Player player, @NotNull String newTitle) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Inventory titles must be updated on the server thread.");
        }

        InventoryView view = player.getOpenInventory();
        try {
            view.setTitle(newTitle);
        } catch (IllegalArgumentException | UnsupportedOperationException ignored) {
            // Some non-creatable vanilla views reject title changes. Failing closed leaves
            // the current view intact instead of constructing version-sensitive packets.
        }
    }
}
