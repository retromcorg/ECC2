package org.retromc.evolutions.bukkit.platform;

import com.legacyminecraft.poseidon.network.connection.PlayerConnection;
import com.legacyminecraft.poseidon.network.protocol.ProtocolManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;

/**
 * Everything that talks to the packet and connection layer of the server, which differs between Poseidon lines.
 * <p>
 * Poseidon V2 variant: packets are registered with the ProtocolManager and sent through PlayerConnection.
 */
public final class Platform {
    private Platform() {
    }

    /**
     * @return a server configuration problem that stops ECC talking to clients, or null if there is none.
     */
    public static String configurationProblem() {
        // Poseidon V2 needs no server configuration for packets. The V1 variant checks poseidon.yml here.
        return null;
    }

    /**
     * @return false if either packet could not be registered. registerDuplexPacket returns false rather than
     * throwing when an id or class is taken.
     */
    public static boolean registerPackets(EvolutionClientControl plugin) {
        ProtocolManager protocolManager = Bukkit.getProtocolManager();
        boolean jsonRegistered = protocolManager.registerDuplexPacket(plugin, Packet221JsonEvent.PACKET_ID, Packet221JsonEvent.class, Packet221JsonEvent.CODEC);
        boolean pingRegistered = protocolManager.registerDuplexPacket(plugin, Packet222Ping.PACKET_ID, Packet222Ping.class, Packet222Ping.CODEC);
        return jsonRegistered && pingRegistered;
    }

    /** Releases the packet ids so the plugin can be re-enabled without a server restart. */
    public static void unregisterPackets() {
        ProtocolManager protocolManager = Bukkit.getProtocolManager();
        protocolManager.unregisterDuplexPacket(Packet221JsonEvent.class);
        protocolManager.unregisterDuplexPacket(Packet222Ping.class);
    }

    public static boolean sendPacket(Player player, Packet221JsonEvent packet) {
        PlayerConnection connection = player.getConnection();
        if (connection == null) {
            return false;
        }
        connection.sendPacket(packet);
        return true;
    }

    public static boolean sendPacket(Player player, Packet222Ping packet) {
        PlayerConnection connection = player.getConnection();
        if (connection == null) {
            return false;
        }
        connection.sendPacket(packet);
        return true;
    }

    /**
     * @return the connection type the client sent at login (40 is Beta Evolutions V1), or -1 if the player
     * has no connection.
     */
    public static int getConnectionFlags(Player player) {
        PlayerConnection connection = player.getConnection();
        if (connection == null) {
            return -1;
        }
        // Poseidon owns the top bit of the login flags byte (plugin messaging support), so mask it off
        return connection.getConnectionFlags() & 0x7F;
    }
}
