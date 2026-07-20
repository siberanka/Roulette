package me.matsubara.roulette.listener;

import me.matsubara.roulette.RoulettePlugin;
import me.matsubara.roulette.game.Game;
import me.matsubara.roulette.game.data.Bet;
import me.matsubara.roulette.gui.BetsGUI;
import me.matsubara.roulette.gui.ChipGUI;
import me.matsubara.roulette.gui.ConfirmGUI;
import me.matsubara.roulette.gui.GameGUI;
import me.matsubara.roulette.gui.RouletteGUI;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

public final class InventoryClose implements Listener {

    private final RoulettePlugin plugin;

    public InventoryClose(RoulettePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClose(@NotNull InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        Inventory inventory = event.getInventory();
        if (!(inventory.getHolder() instanceof RouletteGUI rouletteGUI)) return;

        boolean wasCurrent = plugin.getGuiSessionRegistry().owns(player, rouletteGUI);
        plugin.getGuiSessionRegistry().close(player, rouletteGUI);

        if (inventory.getHolder() instanceof GameGUI gui) {
            int taskId = gui.getTaskId();
            if (taskId != -1) plugin.getServer().getScheduler().cancelTask(taskId);
            return;
        }

        if (plugin.isShuttingDown() || !wasCurrent || !player.isOnline()) return;

        Game game = plugin.getGameManager().getGameByPlayer(player);
        if (game == null) return;

        Bet bet = game.getSelectedBet(player);
        if (bet == null) return;

        if (inventory.getHolder() instanceof ChipGUI chip) {
            // The player already selected a chip.
            if (bet.hasChip()) return;

            // We only want to force the first bet.
            if (chip.isNewBet()) return;

            // The time for selecting a chip is over.
            if (game.getState().isSpinning()) return;

            plugin.getServer().getScheduler().runTaskLater(plugin, () -> plugin.runSafely(
                    "The required chip menu could not be restored safely.", () -> {
                if (!player.isOnline() || plugin.getGameManager().getGameByPlayer(player) != game) return;
                // Ignore bet-all inventory.
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof ConfirmGUI confirm) {
                    if (confirm.getType() == ConfirmGUI.ConfirmType.BET_ALL) return;
                }
                if (player.getOpenInventory().getTopInventory().getHolder() instanceof RouletteGUI) return;

                // Never revive an invalidated holder; issue a fresh authoritative session.
                new ChipGUI(game, player, chip.isNewBet(), chip.getCurrentPage());
            }), 2L);
            return;
        }

        if (!(inventory.getHolder() instanceof ConfirmGUI gui)) return;

        ConfirmGUI.ConfirmType type = gui.getType();
        if (type.isLeave()) return;

        // The time for selecting a chip is over.
        if (game.getState().isSpinning()) return;

        if (type.isDone()) {
            // The player is done, no need to re-open the bet GUI.
            if (game.isDone(player)) return;

            runTask(() -> new BetsGUI(game, player, gui.getPreviousPage()));
            return;
        }

        // The player selected a chip, no need to re-open the chip GUI.
        if (bet.hasChip()) return;

        // The player closed the confirm bet-all menu but didn't confirmed, re-open the chip menu.
        runTask(() -> {
            ChipGUI chip = gui.getSourceGUI();
            if (chip == null || !player.isOnline()) return;
            new ChipGUI(game, player, chip.isNewBet(), gui.getPreviousPage());
        });
    }

    private void runTask(Runnable runnable) {
        if (plugin.isShuttingDown()) return;
        plugin.getServer().getScheduler().runTask(plugin,
                () -> plugin.runSafely("A menu recovery action failed safely.", runnable));
    }
}
