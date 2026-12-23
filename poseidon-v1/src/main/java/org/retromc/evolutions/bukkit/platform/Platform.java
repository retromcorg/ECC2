package org.retromc.evolutions.bukkit.platform;

import com.legacyminecraft.poseidon.PoseidonConfig;
import net.minecraft.server.NetServerHandler;
import net.minecraft.server.Packet;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;

/**
 * Everything that talks to the packet and connection layer of the server, which differs between Poseidon lines.
 * <p>
 * Poseidon V1 variant: packets are net.minecraft.server packets sent through the NetServerHandler of the player.
 */
public final class Platform {
    private Platform() {
    }

    /**
     * @return a server configuration problem that stops ECC talking to clients, or null if there is none.
     */
    public static String configurationProblem() {
        // Without this, V1 never fires PlayerReceivePacketEvent, so no client handshake response is ever seen.
        if (!PoseidonConfig.getInstance().getBoolean("settings.packet-events.enabled", false)) {
            return "settings.packet-events.enabled is false in poseidon.yml. Set it to true and restart the server, otherwise ECC cannot receive anything from Beta Evolutions clients.";
        }
        return null;
    }

    /**
     * @return false if either packet could not be registered. On V1 that also happens when the plugin is
     * re-enabled without a server restart, because V1 cannot release a packet id.
     */
    public static boolean registerPackets(EvolutionClientControl plugin) {
        try {
            Packet.registerPacket(Packet221JsonEvent.PACKET_ID, true, true, Packet221JsonEvent.class);
            Packet.registerPacket(Packet222Ping.PACKET_ID, true, true, Packet222Ping.class);
            return true;
        } catch (IllegalArgumentException e) {
            // Duplicate packet id or class
            return false;
        }
    }

    public static void unregisterPackets() {
        // Poseidon V1 has no way to release a packet id.
    }

    public static boolean sendPacket(Player player, Packet221JsonEvent packet) {
        return send(player, packet);
    }

    public static boolean sendPacket(Player player, Packet222Ping packet) {
        return send(player, packet);
    }

    /**
     * @return the connection type the client sent at login (40 is Beta Evolutions V1), or -1 if the player
     * has no connection.
     */
    public static int getConnectionFlags(Player player) {
        NetServerHandler handler = getHandler(player);
        return handler == null ? -1 : handler.getRawConnectionType();
    }

    private static boolean send(Player player, Packet packet) {
        NetServerHandler handler = getHandler(player);
        if (handler == null) {
            return false;
        }
        handler.sendPacket(packet);
        return true;
    }

    private static NetServerHandler getHandler(Player player) {
        if (!(player instanceof CraftPlayer)) {
            return null;
        }
        return ((CraftPlayer) player).getHandle().netServerHandler;
    }
}
