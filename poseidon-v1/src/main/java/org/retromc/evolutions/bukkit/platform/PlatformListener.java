package org.retromc.evolutions.bukkit.platform;

import com.legacyminecraft.poseidon.event.PlayerReceivePacketEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.painting.PaintingPlaceEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.listeners.ECCListener;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;
import org.retromc.evolutions.bukkit.painting.PaintingSelectorManager;

/**
 * Holds the handlers that need an explicit priority or a server-specific packet event, and forwards them to
 * the shared code. The priority type on {@code @EventHandler} differs between Poseidon lines.
 * <p>
 * Poseidon V1 variant: {@code Event.Priority} and {@code PlayerReceivePacketEvent}.
 */
public class PlatformListener implements Listener {
    private final EvolutionClientControl plugin;
    private final ECCListener eccListener;
    private final PaintingSelectorManager paintingSelector;

    public PlatformListener(EvolutionClientControl plugin, ECCListener eccListener, PaintingSelectorManager paintingSelector) {
        this.plugin = plugin;
        this.eccListener = eccListener;
        this.paintingSelector = paintingSelector;
    }

    @EventHandler(priority = Event.Priority.Monitor)
    public void onPlayerJoin(PlayerJoinEvent event) {
        eccListener.onPlayerJoin(event);
    }

    @EventHandler(priority = Event.Priority.Highest)
    public void onPaintingPlace(PaintingPlaceEvent event) {
        paintingSelector.onPaintingPlace(event);
    }

    @EventHandler(priority = Event.Priority.Monitor)
    public void onPlayerReceivePacket(PlayerReceivePacketEvent event) {
        if (event.getPacket() instanceof Packet222Ping) {
            Player player = plugin.getServer().getPlayerExact(event.getUsername());
            if (player != null) {
                plugin.getPingTracker().handlePingResponse(player, ((Packet222Ping) event.getPacket()).time);
            }
            return;
        }

        if (event.getPacket() instanceof Packet221JsonEvent) {
            Player player = plugin.getServer().getPlayerExact(event.getUsername());
            eccListener.handleIncomingJson(player, ((Packet221JsonEvent) event.getPacket()).jsonString);
        }
    }
}
