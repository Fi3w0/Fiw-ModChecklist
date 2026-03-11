package dev.fiw.modsapi.verification;

import dev.fiw.modsapi.network.ModEntry;
import dev.fiw.modsapi.security.KeyDerivation;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Server-side: verifies the HMAC and checks the mod list against the whitelist.
 */
public final class ResponseVerifier {

    public record VerificationResult(boolean passed, String reason) {}

    public static VerificationResult verify(byte[] nonce, List<ModEntry> mods, byte[] clientHmac) {
        // 1. Recompute HMAC with the same key and same canonical form
        byte[] expectedHmac;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(KeyDerivation.deriveKey(), "HmacSHA256"));
            mac.update(nonce);
            for (ModEntry entry : mods) {
                mac.update((entry.modId() + ":" + entry.sha256() + "\n").getBytes(StandardCharsets.UTF_8));
            }
            expectedHmac = mac.doFinal();
        } catch (Exception e) {
            return new VerificationResult(false, "Server HMAC computation failed: " + e.getMessage());
        }

        // 2. Constant-time HMAC comparison (prevents timing attacks)
        if (!MessageDigest.isEqual(expectedHmac, clientHmac)) {
            return new VerificationResult(false, "HMAC mismatch — possible tampered mod");
        }

        // 3. Check mod list against whitelist
        WhitelistConfig config = WhitelistConfig.getInstance();

        for (ModEntry entry : mods) {
            if (!config.isAllowed(entry.modId())) {
                return new VerificationResult(false, "Unknown mod: " + entry.modId());
            }

            String expectedHash = config.getExpectedHash(entry.modId());
            if (expectedHash != null && !expectedHash.equals(entry.sha256())) {
                return new VerificationResult(false,
                        "Hash mismatch for mod: " + entry.modId() + " (tampered or wrong version)");
            }
        }

        // 4. Check all required mods are present
        java.util.Set<String> presentMods = new java.util.HashSet<>();
        mods.forEach(e -> presentMods.add(e.modId()));

        for (String required : config.getRequiredModIds()) {
            if (!presentMods.contains(required)) {
                return new VerificationResult(false, "Missing required mod: " + required);
            }
        }

        return new VerificationResult(true, "OK");
    }

    private ResponseVerifier() {}
}
