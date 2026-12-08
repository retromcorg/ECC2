package org.retromc.evolutions.bungee;

import net.md_5.bungee.api.scheduler.ScheduledTask;
import net.md_5.bungee.connection.InitialHandler;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One client connection, from the handshake stage of the login until the connection closes.
 */
public final class Session {

    private final UUID uuid;
    private final InitialHandler connection;

    /** True from sending the proxy's handshake initiation until its response is claimed or times out. */
    final AtomicBoolean awaitingHandshake = new AtomicBoolean();
    volatile ScheduledTask handshakeTimeout;

    Session(UUID uuid, InitialHandler connection) {
        this.uuid = uuid;
        this.connection = connection;
    }

    public UUID getUuid() {
        return uuid;
    }

    public InitialHandler getConnection() {
        return connection;
    }

    public boolean isAwaitingHandshake() {
        return awaitingHandshake.get();
    }

    public ScheduledTask handshakeTimeoutTask() {
        return handshakeTimeout;
    }

    public boolean isClosed() {
        return connection.getCh() == null || connection.getCh().isClosed() || !connection.getCh().getHandle().isActive();
    }
}
