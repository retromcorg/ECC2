package org.retromc.evolutions.bukkit.voip;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.util.config.Configuration;
import org.retromc.evolutions.bukkit.EvolutionClientControl;

import java.io.File;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/**
 * Voice mutes, kept in voip-muted.yml. Only ever touched from the server thread: the relay thread reads the
 * result through {@link VoipStateTracker.VoipPlayerState#canTalk()}.
 */
public class VoipMuteManager {
    private static final String FILE_NAME = "voip-muted.yml";

    private final EvolutionClientControl plugin;
    private final File mutedFile;

    // Lower case player name > mute
    private final Map<String, MutedPlayer> mutedPlayers = new HashMap<>();

    public VoipMuteManager(EvolutionClientControl plugin) {
        this.plugin = plugin;
        this.mutedFile = new File(plugin.getDataFolder(), FILE_NAME);
        load();
    }

    private void load() {
        if (!mutedFile.exists()) {
            return;
        }

        try {
            Configuration file = new Configuration(mutedFile);
            file.load();

            List<String> names = file.getKeys();
            if (names == null) {
                return;
            }

            for (String name : names) {
                Object muteTime = file.getProperty(name + ".muteTime");
                Object duration = file.getProperty(name + ".duration");
                if (!(muteTime instanceof Number) || !(duration instanceof Number)) {
                    plugin.logger(Level.WARNING, "Skipping malformed entry '" + name + "' in " + FILE_NAME);
                    continue;
                }
                mutedPlayers.put(key(name), new MutedPlayer(name, ((Number) muteTime).longValue(), ((Number) duration).longValue()));
            }
        } catch (RuntimeException e) {
            plugin.logger(Level.SEVERE, "Failed to load " + FILE_NAME + ": " + e);
        }
    }

    public void save() {
        try {
            Configuration file = new Configuration(mutedFile);
            for (MutedPlayer muted : mutedPlayers.values()) {
                file.setProperty(muted.getPlayerName() + ".muteTime", muted.getMuteTime());
                file.setProperty(muted.getPlayerName() + ".duration", muted.getDuration());
            }
            if (!file.save()) {
                plugin.logger(Level.SEVERE, "Failed to save " + FILE_NAME);
            }
        } catch (RuntimeException e) {
            plugin.logger(Level.SEVERE, "Failed to save " + FILE_NAME + ": " + e);
        }
    }

    /**
     * @param durationMillis length of the mute, or 0 for a permanent mute
     */
    public void mute(String playerName, long durationMillis) {
        mutedPlayers.put(key(playerName), new MutedPlayer(playerName, System.currentTimeMillis(), durationMillis));
        save();
        plugin.logger(Level.INFO, "Voice muted " + playerName + (durationMillis == 0 ? " permanently" : " for " + (durationMillis / 1000) + "s"));
    }

    /**
     * @return the stored name of the player that was unmuted, or null if they were not muted
     */
    public String unmute(String playerName) {
        MutedPlayer removed = mutedPlayers.remove(key(playerName));
        if (removed == null) {
            return null;
        }
        save();
        plugin.logger(Level.INFO, "Voice unmuted " + removed.getPlayerName());
        return removed.getPlayerName();
    }

    public boolean isMuted(String playerName) {
        MutedPlayer muted = mutedPlayers.get(key(playerName));
        return muted != null && !muted.isExpired();
    }

    /** Drops mutes that have run out and tells the player if they are online. */
    public void cleanupExpired() {
        boolean changed = false;

        Iterator<MutedPlayer> iterator = mutedPlayers.values().iterator();
        while (iterator.hasNext()) {
            MutedPlayer muted = iterator.next();
            if (!muted.isExpired()) {
                continue;
            }

            iterator.remove();
            changed = true;
            plugin.logger(Level.INFO, "Voice mute expired for " + muted.getPlayerName());

            Player player = plugin.getServer().getPlayerExact(muted.getPlayerName());
            if (player != null && player.isOnline()) {
                player.sendMessage(ChatColor.GREEN + "[VOIP] Your voice mute has expired.");
            }
        }

        if (changed) {
            save();
        }
    }

    public int getMutedCount() {
        return mutedPlayers.size();
    }

    private static String key(String playerName) {
        return playerName.toLowerCase(Locale.ROOT);
    }
}
