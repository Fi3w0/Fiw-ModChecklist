package dev.fiw.modsapi.security;

/**
 * Decodes XOR-obfuscated byte arrays into strings at runtime.
 * This makes static analysis of decompiled code slightly harder.
 * Not true cryptographic security — just raises the bar for casual attackers.
 */
public final class ObfuscationHelper {

    // XOR key used to encode sensitive constants. Split across two parts.
    private static final byte[] KEY_A = {0x46, 0x69, 0x77, 0x53, 0x4D, 0x50};
    private static final byte[] KEY_B = {0x32, 0x30, 0x32, 0x35, 0x4B, 0x65};

    public static String decode(byte[] encoded) {
        byte[] key = buildKey();
        byte[] result = new byte[encoded.length];
        for (int i = 0; i < encoded.length; i++) {
            result[i] = (byte) (encoded[i] ^ key[i % key.length]);
        }
        return new String(result, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static byte[] buildKey() {
        byte[] combined = new byte[KEY_A.length + KEY_B.length];
        System.arraycopy(KEY_A, 0, combined, 0, KEY_A.length);
        System.arraycopy(KEY_B, 0, combined, KEY_A.length, KEY_B.length);
        return combined;
    }

    private ObfuscationHelper() {}
}
