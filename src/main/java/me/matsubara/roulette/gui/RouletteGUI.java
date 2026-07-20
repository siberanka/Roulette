package me.matsubara.roulette.gui;

import me.matsubara.roulette.RoulettePlugin;
import me.matsubara.roulette.game.Game;
import me.matsubara.roulette.util.ItemBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

public abstract class RouletteGUI implements InventoryHolder {

    protected final RoulettePlugin plugin;
    protected final String name;
    protected final boolean paginated;
    protected int currentPage;
    protected int pages;
    private final UUID sessionId = UUID.randomUUID();
    private volatile boolean active = true;

    public RouletteGUI(RoulettePlugin plugin, String name) {
        this(plugin, name, false);
    }

    public RouletteGUI(RoulettePlugin plugin, String name, boolean paginated) {
        this.plugin = plugin;
        this.name = name;
        this.paginated = paginated;
    }

    public ItemBuilder getItem(String path) {
        return plugin.getItem(name + ".items." + path);
    }

    public abstract Game getGame();

    public UUID getSessionId() {
        return sessionId;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public boolean isActive() {
        return active;
    }

    public void invalidate() {
        active = false;
    }

    public void protectContents() {
        Inventory inventory = getInventory();
        String session = sessionId.toString();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) continue;

            ItemMeta meta = item.getItemMeta();
            if (meta == null) continue;
            String protectedSession = meta.getPersistentDataContainer()
                    .get(plugin.getMenuSessionKey(), PersistentDataType.STRING);
            Integer protectedSlot = meta.getPersistentDataContainer()
                    .get(plugin.getMenuSlotKey(), PersistentDataType.INTEGER);
            if (session.equals(protectedSession) && Integer.valueOf(slot).equals(protectedSlot)) continue;

            meta.getPersistentDataContainer().set(plugin.getMenuSessionKey(), PersistentDataType.STRING, session);
            meta.getPersistentDataContainer().set(plugin.getMenuSlotKey(), PersistentDataType.INTEGER, slot);
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }
    }

    public boolean isProtectedItem(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer()
                .has(plugin.getMenuSessionKey(), PersistentDataType.STRING);
    }

    public void handle(InventoryClickEvent event) {
        if (paginated) changePage(event);
    }

    public void updateInventory() {

    }

    public boolean isCustomItem(@NotNull ItemStack item, String name) {
        ItemMeta meta = item.getItemMeta();
        return meta != null && Objects.equals(meta.getPersistentDataContainer().get(plugin.getItemIdKey(), PersistentDataType.STRING), name);
    }

    public int isCustomItem(ItemStack item, String first, String second) {
        return isCustomItem(item, first) ? -1 : isCustomItem(item, second) ? 1 : 0;
    }

    protected void closeInventory(@NotNull Player player) {
        invalidate();
        if (!plugin.isShuttingDown()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.runSafely(
                    "The " + name + " GUI could not be closed safely.",
                    () -> {
                        if (player.getOpenInventory().getTopInventory().getHolder() == this) {
                            player.closeInventory();
                        }
                    }));
        }
    }

    protected void runTask(Runnable runnable) {
        invalidate();
        if (!plugin.isShuttingDown()) {
            plugin.getServer().getScheduler().runTask(plugin,
                    () -> plugin.runSafely("A " + name + " GUI action failed safely.", runnable));
        }
    }

    protected final void openInventory(@NotNull Player player, @NotNull Inventory inventory) {
        protectContents();
        plugin.getGuiSessionRegistry().open(player, this, inventory);
    }

    protected void changePage(@NotNull InventoryClickEvent event) {
        ItemStack current = event.getCurrentItem();

        int direction = isCustomItem(current, "previous", "next");
        if (direction == 0) return;

        boolean shift = event.getClick().isShiftClick();

        if (direction == -1) {
            currentPage = shift ? 0 : currentPage - 1;
        } else {
            currentPage = shift ? pages - 1 : currentPage + 1;
        }

        updateInventory();
    }
}
