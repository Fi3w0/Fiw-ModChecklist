package dev.fiw.modsapi.network;

import dev.fiw.modsapi.FiwModsApi;
import dev.fiw.modsapi.verification.ModCollector;
import dev.fiw.modsapi.verification.ResponseSigner;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;

import java.util.List;

public final class ClientPacketHandler {

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ModChannels.CHALLENGE, (client, networkHandler, buf, responseSender) -> {
            byte[] nonce = buf.readByteArray(32);

            // Do heavy work off the network thread
            client.execute(() -> {
                try {
                    List<ModEntry> mods = ModCollector.collect();
                    byte[] hmac = ResponseSigner.sign(nonce, mods);

                    PacketByteBuf response = PacketByteBufs.create();
                    response.writeVarInt(mods.size());
                    for (ModEntry entry : mods) {
                        response.writeString(entry.modId(), 256);
                        response.writeString(entry.sha256(), 64);
                    }
                    response.writeVarInt(hmac.length);
                    response.writeByteArray(hmac);

                    ClientPlayNetworking.send(ModChannels.RESPONSE, response);
                    FiwModsApi.LOGGER.info("[FiwModsAPI] Sent verification response ({} mods)", mods.size());
                } catch (Exception e) {
                    FiwModsApi.LOGGER.error("[FiwModsAPI] Error during verification", e);
                }
            });
        });
    }
}
