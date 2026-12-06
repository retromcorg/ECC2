package org.retromc.evolutions.bungee;

import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.protocol.Vanilla;
import net.md_5.bungee.protocol.packet.DefinedPacket;
import org.retromc.evolutions.bungee.cookies.CookieService;
import org.retromc.evolutions.bungee.events.EventTasks;
import org.retromc.evolutions.bungee.models.ClientStatus;
import org.retromc.evolutions.bungee.network.JsonPacketInterceptor;
import org.retromc.evolutions.bungee.packets.Packet221JsonEvent;
import org.retromc.evolutions.bungee.packets.Packet222Ping;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class EvolutionClientControlBungee extends Plugin {

    private final ConcurrentHashMap<UUID, ClientStatus> clientStatuses = new ConcurrentHashMap<>(); // Track the client info (if they are using beta evo, etc) for each player

    // Set with -Decc.debug=true; the proxy plugin has no config file
    private final boolean debugLogging = Boolean.getBoolean("ecc.debug");

    private ClientSessions sessions;
    private EventTasks eventTasks;
    private CookieService cookieService;
    private EvolutionsAPI api;
    private boolean packetsRegistered;

    @SuppressWarnings("unchecked")
    private static final Class<? extends DefinedPacket>[] PACKETS = new Class[]{Packet221JsonEvent.class, Packet222Ping.class};

    @Override
    public void onEnable() {
        sessions = new ClientSessions(this);
        eventTasks = new EventTasks(this);
        cookieService = new CookieService(this);
        api = new EvolutionsApiImpl(this);

        if (!registerPackets()) {
            return;
        }

        getProxy().getPluginManager().registerListener(this, new BungeeListener(this));
    }

    @Override
    public void onDisable() {
        if (sessions != null) {
            for (Session session : sessions.all()) {
                if (session.getConnection().getCh() == null) {
                    continue;
                }
                JsonPacketInterceptor interceptor = session.getConnection().getCh().getHandle().pipeline().get(JsonPacketInterceptor.class);
                if (interceptor != null) {
                    interceptor.shutdown();
                } else {
                    cookieService.onSessionEnd(session.getUuid());
                }
            }
        }
        unregisterPackets();
    }

    private boolean registerPackets() {
        Class[] classes = Vanilla.getInstance().getClasses();
        for (Class<? extends DefinedPacket> packet : PACKETS) {
            int id = packetId(packet);
            Class existing = classes[id];
            if (existing != null && existing != packet) {
                getLogger().log(Level.SEVERE, "Packet " + id + " is already registered to " + existing.getName()
                        + ". Evolutions Client Control will not talk to clients on this proxy.");
                return false;
            }
        }
        for (Class<? extends DefinedPacket> packet : PACKETS) {
            int id = packetId(packet);
            Vanilla.getInstance().getConstructors()[id] = null;
            classes[id] = packet;
        }
        packetsRegistered = true;
        return true;
    }

    /** Clears the protocol entries so the plugin's class loader can go away on a reload. */
    private void unregisterPackets() {
        if (!packetsRegistered) {
            return;
        }
        for (Class<? extends DefinedPacket> packet : PACKETS) {
            int id = packetId(packet);
            Vanilla.getInstance().getClasses()[id] = null;
            Vanilla.getInstance().getConstructors()[id] = null;
        }
        packetsRegistered = false;
    }

    private static int packetId(Class<? extends DefinedPacket> packet) {
        return packet == Packet221JsonEvent.class ? Packet221JsonEvent.PACKET_ID : Packet222Ping.PACKET_ID;
    }

    public void logger(Level level, String message) {
        getLogger().log(level, message);
    }

    public void debugLogger(Level level, String message) {
        if (debugLogging) {
            getLogger().log(level, "[DEBUG] " + message);
        }
    }

    public void setClientStatus(UUID playerUUID, ClientStatus status) {
        clientStatuses.put(playerUUID, status);
    }

    public void removeClientStatus(UUID playerUUID) {
        clientStatuses.remove(playerUUID);
    }

    public ConcurrentHashMap<UUID, ClientStatus> getClientStatuses() {
        return clientStatuses;
    }

    public EventTasks getEventTasks() {
        return eventTasks;
    }

    public EvolutionsAPI getApi() {
        return api;
    }

    public ClientSessions getSessions() {
        return sessions;
    }

    public CookieService getCookieService() {
        return cookieService;
    }
}
