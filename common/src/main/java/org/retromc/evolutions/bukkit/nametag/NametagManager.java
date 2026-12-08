package org.retromc.evolutions.bukkit.nametag;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.core.utils.TagColor;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

public class NametagManager {
    private static final String COLOR_PERMISSION_PREFIX = "evolutions.client.nametag.color.";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final EvolutionClientControl plugin;
    private final File storageFile;
    private final JsonObject storage;

    public NametagManager(EvolutionClientControl plugin) {
        this.plugin = plugin;
        this.storageFile = new File(plugin.getDataFolder(), "nametags.json");
        this.storage = new JsonObject();
        loadStorage();
    }

    public TagColor getStoredColor(UUID uuid) {
        JsonElement stored = storage.get(uuid.toString());
        if (stored == null || stored.isJsonNull()) {
            return null;
        }

        String value = stored.getAsString().trim();
        if (value.isEmpty()) {
            return null;
        }

        try {
            return TagColor.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public TagColor getValidatedColor(Player player) {
        TagColor stored = getStoredColor(player.getUniqueId());
        if (stored == null) {
            return null;
        }

        return canUseNametag(player, stored) ? stored : null;
    }

    public boolean clearIfInvalid(Player player) {
        TagColor stored = getStoredColor(player.getUniqueId());
        if (stored == null) {
            return false;
        }

        if (canUseNametag(player, stored)) {
            return false;
        }

        setColor(player.getUniqueId(), null);
        return true;
    }

    public boolean canUseColor(Player player, TagColor color) {
        if (color == null) {
            return true;
        }

        if (player.isOp() || player.hasPermission("evolutions.client.admin")) {
            return true;
        }

        String permission = COLOR_PERMISSION_PREFIX + color.name().toLowerCase(Locale.ROOT);
        return player.hasPermission(permission);
    }

    public boolean hasNametagPermission(Player player) {
        return player.isOp()
                || player.hasPermission("evolutions.client.admin")
                || player.hasPermission("evolutions.client.nametag");
    }

    private boolean canUseNametag(Player player, TagColor color) {
        if (!hasNametagPermission(player)) {
            return false;
        }

        return canUseColor(player, color);
    }

    public void setColor(UUID uuid, TagColor color) {
        if (color == null) {
            storage.remove(uuid.toString());
        } else {
            storage.addProperty(uuid.toString(), color.name());
        }
        saveStorage();
    }

    public boolean hasStoredColor(UUID uuid) {
        return storage.has(uuid.toString());
    }

    /**
     * Moves the stored color of {@code oldId} to {@code newId} without saving.
     * The caller must make sure that no color is stored for {@code newId}.
     */
    public void rekeyColor(UUID oldId, UUID newId) {
        JsonElement stored = storage.remove(oldId.toString());
        if (stored != null) {
            storage.add(newId.toString(), stored);
        }
    }

    public void save() {
        saveStorage();
    }


    private void loadStorage() {
        if (!storageFile.exists()) {
            return;
        }

        FileReader reader = null;
        try {
            reader = new FileReader(storageFile);
            JsonElement root = new JsonParser().parse(reader);
            if (root != null && root.isJsonObject()) {
                JsonObject json = root.getAsJsonObject();
                for (String key : json.keySet()) {
                    storage.add(key, json.get(key));
                }
            }
        } catch (IOException e) {
            plugin.logger(java.util.logging.Level.WARNING, "Failed to load nametag data from " + storageFile.getName() + ": " + e.getMessage());
        } catch (Throwable t) {
            plugin.logger(java.util.logging.Level.WARNING, "Failed to parse nametag data from " + storageFile.getName() + ": " + t.getMessage());
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void saveStorage() {
        FileWriter writer = null;
        try {
            writer = new FileWriter(storageFile);
            GSON.toJson(storage, writer);
        } catch (IOException e) {
            plugin.logger(java.util.logging.Level.WARNING, "Failed to save nametag data to " + storageFile.getName() + ": " + e.getMessage());
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }
    }
}
