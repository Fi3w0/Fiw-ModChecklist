package dev.fiw.modsapi.network;

import net.minecraft.util.Identifier;

public final class ModChannels {

    // Server → Client: sends the nonce challenge
    public static final Identifier CHALLENGE = new Identifier("fiw-mods-api", "challenge");

    // Client → Server: sends mod list + HMAC signature
    public static final Identifier RESPONSE = new Identifier("fiw-mods-api", "response");

    private ModChannels() {}
}
