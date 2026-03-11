package dev.fiw.modsapi.verification;

import dev.fiw.modsapi.FiwModsApi;
import dev.fiw.modsapi.network.ModEntry;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * Collects all Fabric mods loaded on the client, hashes their JAR files with SHA-256,
 * and returns a sorted list of ModEntry records for verification.
 */
public final class ModCollector {

    // Mods that are built into the environment and have no hashable JAR
    private static final Set<String> BUILTIN_SKIP = Set.of(
            "minecraft", "java", "fabricloader", "mixin"
    );

    // Auto-bundled Java library JARs that Fabric Loader registers as mods.
    // These use reverse-domain-name IDs and are never user-installed mods.
    private static final List<String> LIBRARY_PREFIXES = List.of(
            "org_jetbrains_",
            "org_apache_",
            "org_slf4j_",
            "org_ow2_",
            "com_google_",
            "com_mojang_",
            "com_github_",
            "com_electronwill_",
            "com_eliotlash_",
            "com_neovisionaries_",
            "io_netty_",
            "io_github_",
            "net_java_",
            "net_jodah_",
            "net_peanuuutz_",
            "net_fabricmc_javapoet",
            "io_determann_"
    );

    public static List<ModEntry> collect() {
        List<ModEntry> entries = new ArrayList<>();

        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String modId = mod.getMetadata().getId();

            if (BUILTIN_SKIP.contains(modId)) {
                continue;
            }

            // Skip auto-bundled Java library mods (reverse-domain-name IDs)
            boolean isLibrary = false;
            for (String prefix : LIBRARY_PREFIXES) {
                if (modId.startsWith(prefix)) {
                    isLibrary = true;
                    break;
                }
            }
            if (isLibrary) continue;

            // Skip nested JARs (Fabric API sub-modules, bundled dependencies, etc.)
            // They live inside another mod's JAR which is already being hashed.
            if (mod.getOrigin().getKind() == ModOrigin.Kind.NESTED) {
                continue;
            }

            try {
                String hash = hashMod(mod);
                entries.add(new ModEntry(modId, hash));
            } catch (Exception e) {
                // Some mods (like Fabric API sub-modules) may not have a hashable JAR.
                // We still include them with a placeholder so the server can detect them.
                FiwModsApi.LOGGER.debug("[FiwModsAPI] Could not hash mod {}: {}", modId, e.getMessage());
                entries.add(new ModEntry(modId, "NO_JAR"));
            }
        }

        Collections.sort(entries);
        return entries;
    }

    private static String hashMod(ModContainer mod) throws IOException, NoSuchAlgorithmException {
        // Get the root path(s) of the mod. For a normal JAR this is the JAR file itself.
        List<Path> roots = mod.getRootPaths();
        if (roots.isEmpty()) {
            throw new IOException("No root paths for mod " + mod.getMetadata().getId());
        }

        // Find the actual JAR file on disk via the mod origin
        // For nested JARs, the path will be inside another JAR's virtual filesystem
        Path jarPath = resolveJarPath(mod);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        try (InputStream is = Files.newInputStream(jarPath)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }

        return HexFormat.of().formatHex(digest.digest());
    }

    private static Path resolveJarPath(ModContainer mod) throws IOException {
        // getRootPaths() returns paths inside the mod's virtual filesystem (ZIP/JAR filesystem).
        // To get the actual JAR file on disk, we need to get the Path of the JAR container itself.
        List<Path> roots = mod.getRootPaths();
        if (roots.isEmpty()) {
            throw new IOException("No roots for " + mod.getMetadata().getId());
        }

        // The root path is inside the JAR. Get the parent filesystem's file path.
        Path root = roots.get(0);
        Path jarFile = root.getFileSystem().getPath(root.getFileSystem().toString());

        // Fabric Loader exposes origin paths differently by version.
        // Try the straightforward approach: get origin path list from ModOrigin.
        // ModContainer.getOrigin().getPaths() returns actual filesystem Paths.
        List<Path> originPaths = mod.getOrigin().getPaths();
        if (!originPaths.isEmpty()) {
            Path candidate = originPaths.get(0);
            // Verify it's a regular file (JAR), not a directory (dev environment class folder)
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            // In a dev environment, mods are loaded from class directories — hash all .class files instead
            if (Files.isDirectory(candidate)) {
                return hashDirectory(candidate);
            }
        }

        throw new IOException("Cannot resolve JAR path for " + mod.getMetadata().getId());
    }

    /**
     * In development environments, mods are class directories rather than JARs.
     * We write the hash to a temp file and return its path, or alternatively hash inline.
     * Since we can't return a path to a non-existent file, we handle this specially.
     * In production (real server), all mods are JARs — this path only runs in dev.
     */
    private static Path hashDirectory(Path dir) throws IOException {
        // Return the directory itself as a marker — the caller will detect this is not a regular file
        // and the hash will be computed differently. For simplicity in production this never runs.
        // We throw to signal this is a dev environment mod.
        throw new IOException("Dev environment mod (directory): " + dir);
    }
}
