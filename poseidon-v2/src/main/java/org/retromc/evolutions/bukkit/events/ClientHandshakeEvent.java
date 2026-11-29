package org.retromc.evolutions.bukkit.events;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.retromc.evolutions.bukkit.models.ClientStatus;

/**
 * Fired on the main thread once a player's Beta Evolutions handshake succeeds and the client is set up,
 * so {@link org.retromc.evolutions.bukkit.EvolutionsAPI} can be used on the player right away.
 */
public class ClientHandshakeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final ClientStatus status;

    public ClientHandshakeEvent(Player player, ClientStatus status) {
        this.player = player;
        this.status = status;
    }

    public Player getPlayer() {
        return player;
    }

    /** Client version and Java version from the handshake. */
    public ClientStatus getStatus() {
        return status;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
