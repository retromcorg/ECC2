package org.retromc.evolutions.bungee.events;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.retromc.evolutions.bungee.EvolutionClientControlBungee;
import org.retromc.evolutions.bungee.packets.Packet221JsonEvent;
import org.retromc.evolutions.bungee.platform.Platform;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.utils.SemVer;

import java.util.logging.Level;

public class EventTasks {

    public EvolutionClientControlBungee plugin;

    public EventTasks(EvolutionClientControlBungee plugin) {
        this.plugin = plugin;
    }

    public boolean sendPacket(final ProxiedPlayer p, final JsonEvent event) {
        return sendPacket(p, event, false);
    }


    // Force will bypass any checks (currently none implemented)
    public boolean sendPacket(final ProxiedPlayer p, final JsonEvent event, final boolean force) {

        // Check player is using Beta Evolution client
        boolean isBetaEvo = plugin.getApi().isBetaEvoClient(p.getUniqueId());

        if (!isBetaEvo && !force) {
            plugin.debugLogger(Level.INFO, "Not sending " + event.getType() + " to non-Beta Evolution client: " + p.getName());
            return false;
        }

        Packet221JsonEvent jsonPacket = new Packet221JsonEvent(event);

        if (!Platform.sendPacket(plugin, p, jsonPacket)) {
            plugin.debugLogger(Level.WARNING, "Failed to send " + event.getType() + " to " + p.getName() + ": no connection");
            return false;
        }

        return true;
    }

    public boolean sendPacket(final ProxiedPlayer p, final JsonEvent event, final String versionRequired, final boolean sendToUnknown) {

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
}
