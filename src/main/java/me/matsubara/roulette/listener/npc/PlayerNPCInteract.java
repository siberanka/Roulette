package me.matsubara.roulette.listener.npc;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlayReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import me.matsubara.roulette.RoulettePlugin;
import me.matsubara.roulette.game.Game;
import me.matsubara.roulette.gui.GameGUI;
import me.matsubara.roulette.npc.NPC;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

public final class PlayerNPCInteract extends SimplePacketListenerAbstract {

    private final RoulettePlugin plugin;

    public PlayerNPCInteract(RoulettePlugin plugin) {
        super(PacketListenerPriority.HIGHEST);
        this.plugin = plugin;
    }

    @Override
    public void onPacketPlayReceive(@NotNull PacketPlayReceiveEvent event) {
        if (plugin.isShuttingDown()) return;
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) return;
        if (!(event.getPlayer() instanceof Player player)) return;

        WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
        WrapperPlayClientInteractEntity.InteractAction action = wrapper.getAction();
        boolean editorInteraction = action == WrapperPlayClientInteractEntity.InteractAction.INTERACT
                || action == WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT;
        if (!editorInteraction && action != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;
        if (editorInteraction && wrapper.getHand() != InteractionHand.MAIN_HAND) return;

        if (!plugin.getInteractionGuard().tryAcquire(
                player.getUniqueId(),
                me.matsubara.roulette.security.InteractionGuard.Channel.NPC_EDITOR,
                Duration.ofMillis(250L))) return;

        int entityId = wrapper.getEntityId();
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.runSafely(
                "An NPC interaction failed safely.",
                () -> handleOnServerThread(player, entityId, action)));
    }

    private void handleOnServerThread(
            @NotNull Player player,
            int entityId,
            @NotNull WrapperPlayClientInteractEntity.InteractAction action) {
        if (plugin.isShuttingDown() || !player.isOnline()) return;

        NPC npc = plugin.getNpcPool().getNPC(entityId).orElse(null);
        if (npc == null) return;

        // We only want to open the game editor IF the player right-clicks the NPC.
        if (action != WrapperPlayClientInteractEntity.InteractAction.INTERACT
                && action != WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT) {
            // Imitate player hit.
            if (npc.isInsideFOV(player)
                    && action == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                npc.animation()
                        .queue(WrapperPlayServerEntityAnimation.EntityAnimationType.SWING_MAIN_ARM)
                        .send(player);
            }
            return;
        }

        // If, for some reason, the game is null, return.
        Game game = plugin.getGameManager().getGameByNPC(npc);
        if (game == null) return;

        // If the player is playing or not sneaking, return.
        if (game.isPlaying(player) || !player.isSneaking() || !canEdit(game, player)) return;

        // For some reason, the event gets called 4 times when right cliking an NPC.
        if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof GameGUI)) {
            new GameGUI(game, player);
        }
    }

    private boolean canEdit(Game game, @NotNull Player player) {
        if (!player.hasPermission("roulette.edit")) return false;
        return game.getOwner().equals(player.getUniqueId()) || player.hasPermission("roulette.edit.others");
    }
}
