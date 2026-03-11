package dev.fiw.modsapi;

import dev.fiw.modsapi.network.ServerPacketHandler;
import dev.fiw.modsapi.verification.ChallengeManager;
import dev.fiw.modsapi.verification.WhitelistConfig;
import dev.fiw.modsapi.freeze.FreezeManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FiwModsApi implements ModInitializer {

    public static final String MOD_ID = "fiw-mods-api";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("[FiwModsAPI] Initializing server-side verification");

        WhitelistConfig.getInstance().load();
        ServerPacketHandler.register();

        // When a player joins: freeze them and send the verification challenge
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            FreezeManager.freeze(player);
            ChallengeManager.createAndSendChallenge(player);
        });

        // When a player disconnects: clean up their verification state
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            java.util.UUID uuid = handler.player.getUuid();
            ChallengeManager.removeChallenge(uuid);
            FreezeManager.unfreeze(uuid);
        });

        // Tick-based timeout check (every 20 ticks = 1 second)
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long timeoutMs = WhitelistConfig.getInstance().getTimeoutSeconds() * 1000L;
            ChallengeManager.getExpiredChallenges(timeoutMs).forEach(uuid -> {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
                if (player != null) {
                    String msg = WhitelistConfig.getInstance().getTimeoutMessage();
                    player.networkHandler.disconnect(net.minecraft.text.Text.literal(msg));
                }
                ChallengeManager.removeChallenge(uuid);
                FreezeManager.unfreeze(uuid);
            });
        });

        // Register /fiwmods command
        dev.fiw.modsapi.command.FiwModsCommand.register();
    }
}
