package dev.fiw.modsapi.freeze;

import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are currently frozen for mod verification.
 * Frozen players cannot move or interact with anything.
 */
public final class FreezeManager {

    private static final Map<UUID, FreezeState> FROZEN = new ConcurrentHashMap<>();

    public static void freeze(ServerPlayerEntity player) {
        FreezeState state = new FreezeState(
                player.getX(), player.getY(), player.getZ(),
                player.getYaw(), player.getPitch(),
                System.currentTimeMillis()
        );
        FROZEN.put(player.getUuid(), state);
    }

    public static void unfreeze(UUID uuid) {
        FROZEN.remove(uuid);
    }

    public static boolean isFrozen(UUID uuid) {
        return FROZEN.containsKey(uuid);
    }

    public static FreezeState getState(UUID uuid) {
        return FROZEN.get(uuid);
    }

    private FreezeManager() {}
}
