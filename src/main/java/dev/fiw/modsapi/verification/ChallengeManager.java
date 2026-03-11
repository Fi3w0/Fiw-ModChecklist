package dev.fiw.modsapi.verification;

import dev.fiw.modsapi.network.ServerPacketHandler;
import net.minecraft.server.network.ServerPlayerEntity;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages pending verification challenges on the server side.
 * Each player gets a unique 32-byte nonce when they join.
 * The nonce is single-use and expires after a configured timeout.
 */
public final class ChallengeManager {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<UUID, PendingChallenge> CHALLENGES = new ConcurrentHashMap<>();

    public static void createAndSendChallenge(ServerPlayerEntity player) {
        byte[] nonce = new byte[32];
        RANDOM.nextBytes(nonce);

        CHALLENGES.put(player.getUuid(), new PendingChallenge(nonce, System.currentTimeMillis()));
        ServerPacketHandler.sendChallenge(player, nonce);
    }

    /**
     * Retrieves and removes the stored nonce for a player.
     * Returns null if no challenge exists (already verified or timed out).
     */
    public static byte[] getAndRemoveChallenge(UUID uuid) {
        PendingChallenge challenge = CHALLENGES.remove(uuid);
        return challenge != null ? challenge.nonce() : null;
    }

    public static void removeChallenge(UUID uuid) {
        CHALLENGES.remove(uuid);
    }

    /**
     * Returns UUIDs of players whose challenges have exceeded the timeout.
     */
    public static List<UUID> getExpiredChallenges(long timeoutMs) {
        long now = System.currentTimeMillis();
        List<UUID> expired = new ArrayList<>();
        CHALLENGES.forEach((uuid, challenge) -> {
            if (now - challenge.timestamp() > timeoutMs) {
                expired.add(uuid);
            }
        });
        return expired;
    }

    private record PendingChallenge(byte[] nonce, long timestamp) {}

    private ChallengeManager() {}
}
