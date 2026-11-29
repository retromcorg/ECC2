package org.retromc.evolutions.bukkit.painting;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.painting.PaintingPlaceEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.core.events.v1.PaintingSelectEvent;
import org.retromc.evolutions.core.privileges.ClientPrivilege;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class PaintingSelectorManager implements Listener {
    private final EvolutionClientControl plugin;

    private final Map<UUID, String> selections = new HashMap<>();
    private volatile NmsPaintingAccess access;

    public PaintingSelectorManager(EvolutionClientControl plugin) {
        this.plugin = plugin;

        try {
            access = NmsPaintingAccess.create();
        }
        catch (ReflectiveOperationException | RuntimeException e) {
            plugin.logger(Level.WARNING, "The painting selector is unavailable, this server's painting internals could not be accessed: " + e);
        }
    }

    public boolean isAvailable() {
        return access != null;
    }

    public void handleSelectEvent(Player player, PaintingSelectEvent event) {
        NmsPaintingAccess nms = access;
        if (nms == null) {
            return;
        }

        UUID uuid = player.getUniqueId();

        if (!plugin.getApi().isBetaEvoClient(uuid)) {
            return;
        }

        if (!canSelect(player)) {
            plugin.logger(Level.WARNING, "Player " + player.getName() + " attempted to select a painting without permission.");
            selections.remove(uuid);
            return;
        }

        String requested = event.art;
        if (requested == null || requested.trim().isEmpty() || requested.equalsIgnoreCase("random")) {
            selections.remove(uuid);
            plugin.debugLogger(Level.INFO, player.getName() + " is placing random paintings again.");
            return;
        }

        String title = nms.canonicalTitle(requested);
        if (title == null) {
            plugin.logger(Level.WARNING, "Player " + player.getName() + " selected an unknown painting: " + requested);
            return;
        }

        selections.put(uuid, title);
        plugin.debugLogger(Level.INFO, player.getName() + " selected the painting " + title + ".");
    }

    public void clear(UUID uuid) {
        selections.remove(uuid);
    }

    // Registered at highest priority by PlatformListener; the priority type differs between Poseidon lines.
    public void onPaintingPlace(PaintingPlaceEvent event) {
        NmsPaintingAccess nms = access;
        Player player = event.getPlayer();
        if (nms == null || player == null || event.isCancelled()) {
            return;
        }

        String title = selections.get(player.getUniqueId());
        if (title == null) {
            return;
        }

        if (!canSelect(player)) {
            selections.remove(player.getUniqueId());
            return;
        }

        try {
            if (nms.applyArt(event.getPainting(), title)) {
                return;
            }
        }
        catch (ReflectiveOperationException | RuntimeException e) {
            // Switch the selector off rather than breaking painting placement for everyone
            access = null;
            selections.clear();
            plugin.logger(Level.SEVERE, "Failed to apply the selected painting, the painting selector is now disabled: " + e);
            return;
        }

        event.setCancelled(true);
        Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, player::updateInventory);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        clear(event.getPlayer().getUniqueId());
    }

    private boolean canSelect(Player player) {
        return player.hasPermission(ClientPrivilege.PAINTING_SELECTOR.getPermissionNode())
                || player.isOp()
                || player.hasPermission("evolutions.client.admin");
    }
}
