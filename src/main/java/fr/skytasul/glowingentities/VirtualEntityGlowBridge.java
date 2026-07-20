package fr.skytasul.glowingentities;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Package-local API bridge for packet-only entities, which have no Bukkit Entity instance.
 */
public final class VirtualEntityGlowBridge {

    private static final ConcurrentMap<Integer, GlowingEntities.EntityIdentifier> IDENTIFIERS = new ConcurrentHashMap<>();

    private VirtualEntityGlowBridge() {
    }

    public static void setGlowing(@NotNull GlowingEntities glowing,
                                  int entityId,
                                  @NotNull String team,
                                  @NotNull Player viewer,
                                  @NotNull ChatColor color,
                                  byte entityFlags) throws ReflectiveOperationException {
        glowing.setGlowing(identifier(entityId), team, viewer, color, entityFlags);
    }

    public static void unsetGlowing(@NotNull GlowingEntities glowing,
                                    int entityId,
                                    @NotNull Player viewer) throws ReflectiveOperationException {
        glowing.unsetGlowing(identifier(entityId), viewer);
    }

    public static void forget(int entityId) {
        IDENTIFIERS.remove(entityId);
    }

    private static GlowingEntities.EntityIdentifier identifier(int entityId) {
        return IDENTIFIERS.computeIfAbsent(entityId, ignored -> world -> OptionalInt.of(entityId));
    }
}
