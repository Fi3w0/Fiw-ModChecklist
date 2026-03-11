package dev.fiw.modsapi.verification;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.fiw.modsapi.FiwModsApi;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Loads and manages the server-side mod whitelist from config/fiw-mods-api/whitelist.json.
 */
public final class WhitelistConfig {

    private static final WhitelistConfig INSTANCE = new WhitelistConfig();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // modId -> expected SHA-256 hex (null means "allowed but hash not enforced")
    private volatile Map<String, String> requiredMods = new HashMap<>();
    private volatile Map<String, String> optionalMods = new HashMap<>();
    private volatile String kickMessage = "This is not the official modpack";
    private volatile String timeoutMessage = "Mod verification timed out. Install the official modpack.";
    private volatile int timeoutSeconds = 10;

    private WhitelistConfig() {}

    public static WhitelistConfig getInstance() {
        return INSTANCE;
    }

    public void load() {
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve("fiw-mods-api");
        Path configFile = configDir.resolve("whitelist.json");

        try {
            if (!Files.exists(configFile)) {
                Files.createDirectories(configDir);
                writeDefaultConfig(configFile);
                FiwModsApi.LOGGER.warn("[FiwModsAPI] Created default whitelist.json — please configure it!");
            }

            try (Reader reader = Files.newBufferedReader(configFile)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                parseConfig(root);
            }

            FiwModsApi.LOGGER.info("[FiwModsAPI] Whitelist loaded: {} required, {} optional mods",
                    requiredMods.size(), optionalMods.size());

        } catch (IOException e) {
            FiwModsApi.LOGGER.error("[FiwModsAPI] Failed to load whitelist.json", e);
        }
    }

    private void parseConfig(JsonObject root) {
        if (root.has("verification")) {
            JsonObject v = root.getAsJsonObject("verification");
            if (v.has("timeout_seconds")) timeoutSeconds = v.get("timeout_seconds").getAsInt();
            if (v.has("kick_message")) kickMessage = v.get("kick_message").getAsString();
            if (v.has("timeout_message")) timeoutMessage = v.get("timeout_message").getAsString();
        }

        Map<String, String> newRequired = new HashMap<>();
        Map<String, String> newOptional = new HashMap<>();

        if (root.has("mods")) {
            JsonObject mods = root.getAsJsonObject("mods");
            parseMods(mods.getAsJsonArray("required"), newRequired);
            parseMods(mods.getAsJsonArray("optional"), newOptional);
        }

        this.requiredMods = Collections.unmodifiableMap(newRequired);
        this.optionalMods = Collections.unmodifiableMap(newOptional);
    }

    private void parseMods(JsonArray array, Map<String, String> target) {
        if (array == null) return;
        for (JsonElement el : array) {
            JsonObject obj = el.getAsJsonObject();
            String id = obj.get("id").getAsString();
            JsonElement sha256El = obj.get("sha256");
            String sha256 = (sha256El != null && !sha256El.isJsonNull()) ? sha256El.getAsString() : null;
            target.put(id, sha256);
        }
    }

    public boolean isAllowed(String modId) {
        return requiredMods.containsKey(modId) || optionalMods.containsKey(modId);
    }

    public boolean isRequired(String modId) {
        return requiredMods.containsKey(modId);
    }

    /** Returns the expected SHA-256 hash for a mod, or null if hash checking is disabled for it. */
    public String getExpectedHash(String modId) {
        if (requiredMods.containsKey(modId)) return requiredMods.get(modId);
        if (optionalMods.containsKey(modId)) return optionalMods.get(modId);
        return null;
    }

    public Set<String> getRequiredModIds() {
        return requiredMods.keySet();
    }

    public String getKickMessage() { return kickMessage; }
    public String getTimeoutMessage() { return timeoutMessage; }
    public int getTimeoutSeconds() { return timeoutSeconds; }

    private void writeDefaultConfig(Path path) throws IOException {
        String defaultJson = """
                {
                  "verification": {
                    "timeout_seconds": 10,
                    "kick_message": "This is not the official modpack",
                    "timeout_message": "Mod verification timed out. Install the official modpack."
                  },
                  "mods": {
                    "required": [
                      {
                        "id": "fiw-mods-api",
                        "sha256": "REPLACE_WITH_ACTUAL_HASH",
                        "description": "Fiw Mods API (this mod — required)"
                      },
                      {
                        "id": "fabric-api",
                        "sha256": "REPLACE_WITH_ACTUAL_HASH",
                        "description": "Fabric API"
                      }
                    ],
                    "optional": [
                      {
                        "id": "sodium",
                        "sha256": "REPLACE_WITH_ACTUAL_HASH",
                        "description": "Sodium renderer (client QoL)"
                      },
                      {
                        "id": "iris",
                        "sha256": "REPLACE_WITH_ACTUAL_HASH",
                        "description": "Iris shaders (client QoL)"
                      },
                      {
                        "id": "modmenu",
                        "sha256": "REPLACE_WITH_ACTUAL_HASH",
                        "description": "Mod Menu (client QoL)"
                      }
                    ]
                  }
                }
                """;
        try (Writer writer = Files.newBufferedWriter(path)) {
            writer.write(defaultJson);
        }
    }
}
