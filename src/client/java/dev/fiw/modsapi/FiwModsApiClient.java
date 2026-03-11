package dev.fiw.modsapi;

import dev.fiw.modsapi.network.ClientPacketHandler;
import net.fabricmc.api.ClientModInitializer;

public class FiwModsApiClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        FiwModsApi.LOGGER.info("[FiwModsAPI] Initializing client-side verification");
        ClientPacketHandler.register();
    }
}
