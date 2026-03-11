package dev.fiw.modsapi.network;

import dev.fiw.modsapi.FiwModsApi;
import dev.fiw.modsapi.freeze.FreezeManager;
import dev.fiw.modsapi.verification.ChallengeManager;
import dev.fiw.modsapi.verification.ResponseVerifier;
import dev.fiw.modsapi.verification.WhitelistConfig;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ServerPacketHandler {

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ModChannels.RESPONSE, ServerPacketHandler::handleResponse);
    }

    private static void handleResponse(
            MinecraftServer server,
            ServerPlayerEntity player,
            ServerPlayNetworkHandler networkHandler,
            PacketByteBuf buf,
            PacketSender responseSender
    ) {
        UUID uuid = player.getUuid();

        // Read mod entries from buffer
        int modCount = buf.readVarInt();
        List<ModEntry> mods = new ArrayList<>(modCount);
        for (int i = 0; i < modCount; i++) {
            String modId = buf.readString(256);
            String sha256 = buf.readString(64);
            mods.add(new ModEntry(modId, sha256));
        }

        // Read HMAC
        int hmacLen = buf.readVarInt();
        byte[] hmac = buf.readByteArray(hmacLen);

        // Retrieve stored nonce
        byte[] nonce = ChallengeManager.getAndRemoveChallenge(uuid);
        if (nonce == null) {
            // No pending challenge for this player (already processed or timed out)
            FreezeManager.unfreeze(uuid);
            return;
        }

        // Verify on the server thread
        server.execute(() -> {
            ResponseVerifier.VerificationResult result = ResponseVerifier.verify(nonce, mods, hmac);

            if (result.passed()) {
                FreezeManager.unfreeze(uuid);
                FiwModsApi.LOGGER.info("[FiwModsAPI] Player {} passed mod verification ({} mods)",
                        player.getName().getString(), mods.size());
            } else {
                String kickMsg = WhitelistConfig.getInstance().getKickMessage();
                FiwModsApi.LOGGER.warn("[FiwModsAPI] Player {} failed verification: {}",
                        player.getName().getString(), result.reason());
                player.networkHandler.disconnect(Text.literal(kickMsg));
                FreezeManager.unfreeze(uuid);
            }
        });
    }

    /**
     * Sends the challenge nonce to the client.
     */
    public static void sendChallenge(ServerPlayerEntity player, byte[] nonce) {
        PacketByteBuf buf = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        buf.writeByteArray(nonce);
        ServerPlayNetworking.send(player, ModChannels.CHALLENGE, buf);
    }
}
