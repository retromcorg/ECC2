package org.retromc.evolutions.bungee.platform;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.retromc.evolutions.bungee.EvolutionClientControlBungee;
import org.retromc.evolutions.bungee.Session;
import org.retromc.evolutions.bungee.packets.Packet221JsonEvent;

/**
 * Everything that talks to the proxy's connection layer.
 * <p>
 * BungeePoseidon variant: packets go out through the connection the player logged in with, which also works before
 * the player is fully connected (during LoginEvent and PostLoginEvent).
 */
public final class Platform {
    private Platform() {
    }

    public static boolean sendPacket(EvolutionClientControlBungee plugin, ProxiedPlayer player, Packet221JsonEvent packet) {
        Session session = plugin.getSessions().get(player);
        if (session == null || session.isClosed()) {
            return false;
        }
        session.getConnection().unsafe().sendPacket(packet);
        return true;
    }
}
