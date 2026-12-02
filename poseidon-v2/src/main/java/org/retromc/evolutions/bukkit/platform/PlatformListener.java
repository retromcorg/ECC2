package org.retromc.evolutions.bukkit.platform;

import com.legacyminecraft.poseidon.event.network.ServerReceivePacketEvent;
import com.legacyminecraft.poseidon.event.profile.PlayerProfileIdChangedEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.painting.PaintingPlaceEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.listeners.ECCListener;
import org.retromc.evolutions.bukkit.listeners.ProfileMigrationListener;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;
import org.retromc.evolutions.bukkit.painting.PaintingSelectorManager;

/**
 * Holds the handlers that need an explicit priority or a server-specific packet event, and forwards them to
 * the shared code. The priority type on {@code @EventHandler} differs between Poseidon lines.
 * <p>
 * Poseidon V2 variant: {@code EventPriority}, {@code ServerReceivePacketEvent} and {@code PlayerProfileIdChangedEvent}.
 */
public class PlatformListener implements Listener {
    private final EvolutionClientControl plugin;
    private final ECCListener eccListener;
    private final PaintingSelectorManager paintingSelector;
    private final ProfileMigrationListener profileMigration;

    public PlatformListener(EvolutionClientControl plugin, ECCListener eccListener, PaintingSelectorManager paintingSelector) {
        this.plugin = plugin;
        this.eccListener = eccListener;
        this.paintingSelector = paintingSelector;
        this.profileMigration = new ProfileMigrationListener(plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        eccListener.onPlayerJoin(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPaintingPlace(PaintingPlaceEvent event) {
        paintingSelector.onPaintingPlace(event);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileIdChanged(PlayerProfileIdChangedEvent event) {
        profileMigration.onProfileIdChanged(event);
    }

    // Fired on the Netty decoder thread, so only thread safe work may happen here directly.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerReceivePacket(ServerReceivePacketEvent event) {
        if (event.getPacket() instanceof Packet222Ping) {
            Player player = event.getPlayer();
            if (player != null) {
                plugin.getPingTracker().handlePingResponse(player, ((Packet222Ping) event.getPacket()).time);
            }
            return;
        }

        if (event.getPacket() instanceof Packet221JsonEvent) {
            eccListener.handleIncomingJson(event.getPlayer(), ((Packet221JsonEvent) event.getPacket()).jsonString);
        }
    }
}
