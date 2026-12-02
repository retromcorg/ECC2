package org.retromc.evolutions.bukkit.listeners;

import com.legacyminecraft.poseidon.event.profile.PlayerProfileIdChangedEvent;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.nametag.NametagManager;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Migrates stored nametag colors when a player's UUID changes. Changes are
 * batched and saved once on the next tick.
 * <p>
 * Poseidon V2 only: {@link PlayerProfileIdChangedEvent} does not exist on V1. Called by the V2
 * {@code PlatformListener}, which registers it at monitor priority.
 */
public class ProfileMigrationListener {

    private final EvolutionClientControl plugin;

    private boolean flushScheduled;
    private int rekeyed;
    private int skipped;

    public ProfileMigrationListener(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    public void onProfileIdChanged(PlayerProfileIdChangedEvent event) {
        UUID oldId = event.getOldId();
        UUID newId = event.getNewId();
        NametagManager nametags = plugin.getNametagManager();
        if (oldId.equals(newId) || !nametags.hasStoredColor(oldId)) return;

        if (nametags.hasStoredColor(newId)) {
            plugin.logger(Level.WARNING, "Not migrating nametag color of " + event.getProfile().getName()
                    + " from " + oldId + " to " + newId + ": a color is already stored for the new UUID");
            skipped++;
            scheduleFlush();
            return;
        }

        nametags.rekeyColor(oldId, newId);
        rekeyed++;
        scheduleFlush();
    }

    private void scheduleFlush() {
        if (flushScheduled) return;
        flushScheduled = true;
        plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, this::flush, 1L);
    }

    private void flush() {
        flushScheduled = false;
        if (rekeyed > 0) {
            plugin.getNametagManager().save();
        }
        plugin.logger(Level.INFO, "Profile migration: " + rekeyed + " nametag colors re-keyed, " + skipped + " skipped");
        rekeyed = 0;
        skipped = 0;
    }
}
