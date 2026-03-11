package dev.fiw.modsapi.verification;

import dev.fiw.modsapi.network.ModEntry;
import dev.fiw.modsapi.security.KeyDerivation;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Computes HMAC-SHA256 over (nonce || canonicalized_mod_list) using the derived key.
 * The mod list must be sorted (ModCollector already returns it sorted).
 */
public final class ResponseSigner {

    public static byte[] sign(byte[] nonce, List<ModEntry> mods) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KeyDerivation.deriveKey(), "HmacSHA256"));

        // Feed nonce first
        mac.update(nonce);

        // Feed canonical mod list: "modId:sha256\n" for each entry (sorted)
        for (ModEntry entry : mods) {
            mac.update((entry.modId() + ":" + entry.sha256() + "\n").getBytes(StandardCharsets.UTF_8));
        }

        return mac.doFinal();
    }

    private ResponseSigner() {}
}
