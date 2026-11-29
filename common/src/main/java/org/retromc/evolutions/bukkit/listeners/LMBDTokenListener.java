package org.retromc.evolutions.bukkit.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.platform.PlatformCustomListener;
import org.retromc.evolutions.core.events.v1.LMBDTokenEvent;
import org.retromc.evolutions.core.protocol.FeatureVersions;
import org.retromc.evolutions.core.privileges.ClientPrivilege;
import org.retromc.retrobridge.api.event.PlayerAuthenticatedEvent;

import java.util.UUID;
import java.util.logging.Level;

// PlatformCustomListener: Poseidon V1 only delivers custom events from other plugins to listeners with its marker.
public class LMBDTokenListener implements PlatformCustomListener {
    private final EvolutionClientControl plugin;

    public LMBDTokenListener(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    // Sensitive data is only sent after the player has authenticated. This is to prevent players from getting
    // sensitive data when connecting on a staff account before authenticating. Technical Beta Evolutions
    // authentication blocks this on RetroMC, but we should still be cautious.
    @EventHandler
    public void onPlayerAuthenticated(PlayerAuthenticatedEvent event) {
        final Player player = event.getPlayer();

        if(!player.isOnline()) {
            plugin.debugLogger(Level.INFO, "Player " + player.getName() + " is no longer online. Aborting authenticated actions.");
            return;
        }

        final String playerName = player.getName();
        final UUID playerUUID = player.getUniqueId();

        plugin.debugLogger(Level.INFO, "Player " + playerName + " with UUID " + playerUUID + " has authenticated.");

        // Check player has permission to receive LMBD evidence token
        if (!(player.hasPermission(ClientPrivilege.LMBD_EVIDENCE_UPLOAD.getPermissionNode()) || player.isOp() || player.hasPermission("evolutions.client.admin"))) {
            plugin.debugLogger(Level.INFO, "Player " + player.getName() + " lacks permission node: " + ClientPrivilege.LMBD_EVIDENCE_UPLOAD.getPermissionNode() + ". No LMBD evidence token will be sent.");
            return;
        }

        if (plugin.getJohnyBans() == null) {
            plugin.logger(Level.WARNING, "JohnyBans plugin is not available. Failed to send a evidence token to player " + player.getName());
            return;
        }

        // Send a LMBD evidence token to the player. Fetch the token async before sending it synchronously to the player.
        plugin.getServer().getScheduler().scheduleAsyncDelayedTask(plugin, () -> {
            String evidenceToken = plugin.getJohnyBans().getEvidenceToken(player.getUniqueId());

            if (evidenceToken == null) {
                plugin.logger(Level.WARNING, "Failed to retrieve evidence token for player " + player.getName());
                return;
            }

            // Send the evidence token to the player via a custom packet synchronously
            plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, () -> {
                LMBDTokenEvent tokenEvent = new LMBDTokenEvent(evidenceToken);

                Player p = plugin.getServer().getPlayerExact(playerName);

                if (p != null && p.isOnline()) {
                    boolean sent = plugin.getEventTasks().sendPacket(p, tokenEvent, FeatureVersions.LMBD, true);

                    if(sent) {
                        plugin.debugLogger(Level.INFO, "Sent LMBD evidence token: " + evidenceToken + " to player " + playerName);
                    } else {
                        plugin.debugLogger(Level.INFO, "Didn't send LMBD evidence token to player " + playerName + ". They are likely not using Beta Evolutions 2 or using an outdated version.");
                    }
                }
            });

        });
    }
}
