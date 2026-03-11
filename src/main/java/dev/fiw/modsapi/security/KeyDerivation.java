package dev.fiw.modsapi.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Derives the HMAC signing key at runtime from the mod's own class bytecode.
 *
 * Strategy: load specific .class files from the mod JAR, concatenate their bytes with a salt,
 * and SHA-256 hash the result. If the mod JAR is tampered with (e.g., to fake the mod list),
 * the class bytes change, the derived key changes, and the HMAC no longer matches the server's.
 *
 * This creates a self-referential integrity check: modifying the mod breaks the key.
 */
public final class KeyDerivation {

    // Salt split across constants to make static analysis harder.
    // These bytes are meaningless outside of this context.
    private static final byte[] SALT_PART_A = {
        0x46, 0x77, 0x4D, 0x41, 0x50, 0x49, 0x5F, 0x53
    };
    private static final byte[] SALT_PART_B = {
        0x41, 0x4C, 0x54, 0x5F, 0x32, 0x30, 0x32, 0x35
    };
    private static final byte[] SALT_PART_C = {
        0x7E, 0x3F, (byte)0x8B, 0x1A, 0x6D, 0x4E, 0x29, 0x0C
    };

    // Classes to read from the JAR. Using internal class resource paths.
    private static final String[] TARGET_CLASSES = {
        "/dev/fiw/modsapi/security/KeyDerivation.class",
        "/dev/fiw/modsapi/verification/ResponseSigner.class",
        "/dev/fiw/modsapi/network/ModChannels.class"
    };

    private static volatile byte[] cachedKey = null;

    public static byte[] deriveKey() {
        if (cachedKey != null) {
            return cachedKey;
        }
        synchronized (KeyDerivation.class) {
            if (cachedKey != null) {
                return cachedKey;
            }
            cachedKey = compute();
        }
        return cachedKey;
    }

    private static byte[] compute() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // Feed the salt parts
            digest.update(SALT_PART_A);
            digest.update(SALT_PART_B);
            digest.update(SALT_PART_C);

            // Feed each target class's bytecode
            for (String classResource : TARGET_CLASSES) {
                byte[] classBytes = loadClassBytes(classResource);
                digest.update(classBytes);
            }

            return digest.digest();
        } catch (Exception e) {
            // Fallback: if we can't read class bytes (unusual env), use salt only.
            // This is weaker but prevents a hard crash. The key will mismatch on
            // a legitimate client if the JAR structure is unexpected.
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                digest.update(SALT_PART_A);
                digest.update(SALT_PART_B);
                digest.update(SALT_PART_C);
                return digest.digest();
            } catch (NoSuchAlgorithmException ex) {
                throw new RuntimeException("SHA-256 not available", ex);
            }
        }
    }

    private static byte[] loadClassBytes(String resourcePath) throws IOException {
        // Load from the classloader — reads directly from the mod JAR at runtime
        try (InputStream is = KeyDerivation.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IOException("Class resource not found: " + resourcePath);
            }
            return is.readAllBytes();
        }
    }

    private KeyDerivation() {}
}
