package org.retromc.evolutions.bungee;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.connection.InitialHandler;
import org.retromc.evolutions.bungee.models.ClientStatus;
import org.retromc.evolutions.bungee.packets.Packet221JsonEvent;
import org.retromc.evolutions.core.events.v1.HandshakeInitiationEvent;
import org.retromc.evolutions.core.events.v1.HandshakeResponseEvent;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Tracks a {@link Session} per player and runs the proxy's side of the Beta Evolutions handshake.
 * Thread safe: called from the login executor, netty event loops and the scheduler.
 */
public class ClientSessions {

    /** How long the login is held for the client's handshake response. */
    public static final long HANDSHAKE_TIMEOUT_SECONDS = 10L;

    private final EvolutionClientControlBungee plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<UUID, Session>();

    public ClientSessions(EvolutionClientControlBungee plugin) {
        this.plugin = plugin;
    }

    /**
     * Creates the session for a connection in the handshake stage. If a player with the same UUID is still online,
     * that player's session stays registered; the new connection gets kicked as already connected during login anyway.
     */
    public Session create(UUID uuid, InitialHandler connection) {
        final Session session = new Session(uuid, connection);
        sessions.compute(uuid, (key, old) -> old == null || old.isClosed() ? session : old);
        return session;
    }

    /**
     * @return true if the session was the registered one for its UUID and was removed, with its status.
     */
    public boolean remove(Session session) {
        if (!sessions.remove(session.getUuid(), session)) {
            return false;
        }
        plugin.removeClientStatus(session.getUuid());
        return true;
    }

    /**
     * Records the handshake result. A connection that is not the registered one for its UUID
     * (a duplicate login that is about to be kicked) does not overwrite the online player's status.
     */
    private void setStatus(Session session, ClientStatus status) {
        if (sessions.get(session.getUuid()) == session) {
            plugin.setClientStatus(session.getUuid(), status);
        }
    }

    public Collection<Session> all() {
        return sessions.values();
    }

    /**
     * The session of this exact connection, or null. A stale session of an earlier connection is not returned.
     */
    public Session get(ProxiedPlayer player) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.getConnection() != player.getPendingConnection()) {
            return null;
        }
        return session;
    }

    /**
     * Sends the proxy's handshake initiation and starts the timeout. {@code onResolved} runs once, when the response
     * is claimed or the timeout fires, on the claiming netty thread or the scheduler thread.
     */
    public void startHandshake(final Session session, final Runnable onResolved) {
        InitialHandler connection = session.getConnection();
        String serverName = ProxyServer.getInstance().getName();

        HandshakeInitiationEvent initiation = new HandshakeInitiationEvent(serverName, plugin.getDescription().getVersion());
        initiation.playerUuid = session.getUuid();

        session.awaitingHandshake.set(true);
        session.handshakeTimeout = ProxyServer.getInstance().getScheduler().schedule(plugin, () -> {
            if (session.awaitingHandshake.compareAndSet(true, false)) {
                plugin.logger(Level.INFO, "No Beta Evolutions handshake response from " + connection.getName() + " within " + HANDSHAKE_TIMEOUT_SECONDS + "s. Continuing the login as a non-Evolutions client.");
                setStatus(session, new ClientStatus());
                onResolved.run();
            }
        }, HANDSHAKE_TIMEOUT_SECONDS, TimeUnit.SECONDS);

        connection.unsafe().sendPacket(new Packet221JsonEvent(initiation));
    }

    /**
     * Takes the client's answer to the proxy's handshake. Only the first response after the proxy's initiation is
     * the proxy's; later ones answer backend handshakes and must be forwarded.
     *
     * @return true if the response was for the proxy (the caller must then not forward it and must resolve the login)
     */
    public boolean claimHandshake(Session session, HandshakeResponseEvent response) {
        if (!session.awaitingHandshake.compareAndSet(true, false)) {
            return false;
        }
        if (session.handshakeTimeout != null) {
            session.handshakeTimeout.cancel();
        }

        String name = session.getConnection().getName();
        if (!response.accepted) {
            plugin.logger(Level.INFO, name + " declined the Beta Evolutions handshake.");
            setStatus(session, new ClientStatus());
        } else {
            plugin.logger(Level.INFO, "Received handshake response from " + name + ": Client Version " + response.betaEvolutionsVersion + ", Client Java Version " + response.javaVersion);
            setStatus(session, new ClientStatus(true, response.betaEvolutionsVersion, response.javaVersion));
        }
        return true;
    }

    /** The connection is not a Beta Evolutions V2 client, so no handshake happens. */
    public void markNonEvolutions(Session session) {
        setStatus(session, new ClientStatus());
    }

    /** Stops waiting for a handshake response (plugin disable). */
    public boolean abortHandshake(Session session) {
        if (!session.awaitingHandshake.compareAndSet(true, false)) {
            return false;
        }
        if (session.handshakeTimeout != null) {
            session.handshakeTimeout.cancel();
        }
        setStatus(session, new ClientStatus());
        return true;
    }
}
