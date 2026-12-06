package org.retromc.evolutions.bungee;

import io.netty.channel.ChannelPipeline;
import net.md_5.bungee.api.connection.PendingConnection;
import net.md_5.bungee.api.event.PlayerHandshakeEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.connection.InitialHandler;
import net.md_5.bungee.event.EventHandler;
import net.md_5.bungee.event.EventPriority;
import net.md_5.bungee.netty.PipelineUtils;
import org.retromc.evolutions.bungee.network.JsonPacketInterceptor;

import java.util.UUID;
import java.util.logging.Level;

public class BungeeListener implements Listener {

    private final EvolutionClientControlBungee plugin;

    public BungeeListener(EvolutionClientControlBungee plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerHandshake(PlayerHandshakeEvent event) {
        PendingConnection pending = event.getConnection();
        if (!(pending instanceof InitialHandler)) {
            return;
        }
        InitialHandler connection = (InitialHandler) pending;
        UUID uuid = event.getProfile() != null ? event.getProfile().getUniqueId() : connection.getUniqueId();
        if (uuid == null || connection.getCh() == null) {
            return;
        }

        Session session = plugin.getSessions().create(uuid, connection);
        ChannelPipeline pipeline = connection.getCh().getHandle().pipeline();
        try {
            pipeline.addBefore(PipelineUtils.BOSS_HANDLER, JsonPacketInterceptor.NAME, new JsonPacketInterceptor(plugin, session));
        } catch (Exception e) {
            // Channel already closed, or the handler is there from a reload
            plugin.getLogger().log(Level.WARNING, "Could not attach the Beta Evolutions packet handler for " + connection.getName(), e);
            plugin.getSessions().remove(session);
        }
    }
}
