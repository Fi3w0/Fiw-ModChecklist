package dev.fiw.modsapi.network;

/**
 * Represents a single mod reported by the client: its mod ID and the SHA-256 hex hash of its JAR file.
 */
public record ModEntry(String modId, String sha256) implements Comparable<ModEntry> {

    @Override
    public int compareTo(ModEntry other) {
        return this.modId.compareTo(other.modId);
    }
}
