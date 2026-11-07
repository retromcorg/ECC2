package org.retromc.evolutions.bukkit.events;

import com.legacyminecraft.poseidon.network.connection.PlayerConnection;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.v1.PlayerListEvent;
import org.retromc.evolutions.core.privileges.ClientPrivilege;
import org.retromc.evolutions.core.utils.SemVer;
import org.retromc.evolutions.core.utils.TagColor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public class EventTasks {

    public EvolutionClientControl plugin;

    public EventTasks(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    public PlayerListEvent generatePlayerListEvent() {
        List<PlayerListEvent.PlayerEntry> playerEntries = new ArrayList<>();

        // Build player entries
        for (Player online : Bukkit.getOnlinePlayers()) {
            UUID uuid = online.getUniqueId();
            String username = online.getName();
            String displayName = online.getDisplayName();

            // Optional: get groups, prefix, suffix from your permission system
            List<String> groups = new ArrayList<>();
            String prefix = null;
            String suffix = null;
            String country = null;

            if (this.plugin.getConfig().getConfigBoolean("settings.player-list.send-country.value").booleanValue()) {
                country = plugin.getIntegrationManager().getCountryCode(online);
            }

            boolean isBetaEvo = plugin.getApi().isBetaEvoClient(uuid);
            long ping = plugin.getPingTracker().getSmoothedPingMs(uuid);

            if (plugin.getIntegrationManager().isFakeQuit(uuid)) {
                continue;
            }
            boolean isVanished = plugin.getIntegrationManager().isVanished(uuid);

            boolean isStaff = online.hasPermission(ClientPrivilege.STAFF_TELEPORT.getPermissionNode()) || online.isOp() || online.hasPermission("evolutions.client.admin");

            TagColor tagColor = plugin.getNametagManager().getValidatedColor(online);
            playerEntries.add(new PlayerListEvent.PlayerEntry(uuid, username, displayName, groups, prefix, suffix, country, isBetaEvo, ping, tagColor, isVanished, isStaff));
        }

        return new PlayerListEvent(playerEntries);
    }

    public void sendJsonEventToAllEvoClients(JsonEvent event) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            UUID uuid = online.getUniqueId();
            boolean isBetaEvo = plugin.getApi().isBetaEvoClient(uuid);
            if (isBetaEvo) {
                sendPacket(online, event);
            }
        }
    }

    public boolean sendPacket(final Player p, final JsonEvent event) {
        return sendPacket(p, event, false);
    }


    // Force will bypass any checks (currently none implemented)
    public boolean sendPacket(final Player p, final JsonEvent event, final boolean force) {

        // Check player is using Beta Evolution client
        boolean isBetaEvo = plugin.getApi().isBetaEvoClient(p.getUniqueId());

        if (!isBetaEvo && !force) {
            plugin.debugLogger(Level.INFO, "Not sending " + event.getType() + " to non-Beta Evolution client: " + p.getName());
            return false;
        }

        Packet221JsonEvent jsonPacket = new Packet221JsonEvent(event);

        if (!p.isOnline()) {
            plugin.debugLogger(Level.WARNING, "Failed to send " + event.getType() + " to offline player: " + p.getName());
            return false;
        }
        final PlayerConnection connection = p.getConnection();
        if (connection == null) {
            plugin.debugLogger(Level.WARNING, "Failed to send " + event.getType() + " to " + p.getName() + ": no connection");
            return false;
        }
        connection.sendPacket(jsonPacket);

        return true;
    }

    /**
     * Send a packet that was already encoded, so one message going to many players is only serialised once.
     * The packet is never modified after construction, so the same instance is safe to send to several connections.
     *
     * @param type event type, only used for debug logging
     */
    public boolean sendEncodedPacket(final Player p, final Packet221JsonEvent packet, final String type) {
        if (!plugin.getApi().isBetaEvoClient(p.getUniqueId())) {
            plugin.debugLogger(Level.INFO, "Not sending " + type + " to non-Beta Evolution client: " + p.getName());
            return false;
        }
        if (!p.isOnline()) {
            plugin.debugLogger(Level.WARNING, "Failed to send " + type + " to offline player: " + p.getName());
            return false;
        }
        final PlayerConnection connection = p.getConnection();
        if (connection == null) {
            plugin.debugLogger(Level.WARNING, "Failed to send " + type + " to " + p.getName() + ": no connection");
            return false;
        }
        connection.sendPacket(packet);
        return true;
    }

    public boolean sendPacket(final Player p, final JsonEvent event, final String versionRequired, final boolean sendToUnknown) {

        // Check player is using Beta Evolution client
        boolean isBetaEvo = plugin.getApi().isBetaEvoClient(p.getUniqueId());

        if (!isBetaEvo) {
            plugin.debugLogger(Level.INFO, "Not sending " + event.getType() + " to non-Beta Evolution client: " + p.getName());
            return false;
        }

        String clientVersion = plugin.getClientStatuses().get(p.getUniqueId()).getVersion();

        SemVer.Result versionCheck = SemVer.compare(clientVersion, versionRequired);

        // Send to newer or same versions
        if (versionCheck == SemVer.Result.NEWER || versionCheck == SemVer.Result.SAME) {
            plugin.debugLogger(Level.INFO, "Sending " + event.getType() + " to compatible client: " + p.getName() + " (Client Version: " + clientVersion + ", Required: " + versionRequired + ")");
            sendPacket(p, event);
            return true;
        }

        if (versionCheck == SemVer.Result.OLDER) {
            plugin.debugLogger(Level.INFO, "Not sending " + event.getType() + " to older version client: " + p.getName() + " (Client Version: " + clientVersion + ", Required: " + versionRequired + ")");
            return false;
        }

        // Send to unknown versions if specified
        if (sendToUnknown && versionCheck == SemVer.Result.UNKNOWN) {
            plugin.debugLogger(Level.INFO, "Sending " + event.getType() + " to unknown version client: " + p.getName() + " (Client Version: " + clientVersion + ", Required: " + versionRequired + ")");
            sendPacket(p, event);
            return true;
        }
        else {
            plugin.debugLogger(Level.INFO, "Not sending " + event.getType() + " to unknown version client: " + p.getName() + " (Client Version: " + clientVersion + ", Required: " + versionRequired + ")");
            return false;
        }

    }

    public void sendJsonEventToAllEvoClients(final JsonEvent event, final String versionRequired, final boolean sendToUnknown) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            UUID uuid = online.getUniqueId();
            boolean isBetaEvo = plugin.getApi().isBetaEvoClient(uuid);
            if (isBetaEvo) {
                sendPacket(online, event, versionRequired, sendToUnknown);
            }
        }
    }
}
