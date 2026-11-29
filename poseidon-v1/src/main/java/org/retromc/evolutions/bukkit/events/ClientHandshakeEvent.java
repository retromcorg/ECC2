package org.retromc.evolutions.bukkit.events;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.retromc.evolutions.bukkit.models.ClientStatus;

/**
 * Fired on the main thread once a player's Beta Evolutions handshake succeeds and the client is set up,
 * so {@link org.retromc.evolutions.bukkit.EvolutionsAPI} can be used on the player right away.
 * <p>
 * Poseidon V1 variant: a legacy named custom event, because V1 has no HandlerList. Listen for it with
 * {@code @EventHandler} on a listener that implements
 * {@code com.legacyminecraft.poseidon.event.PoseidonCustomListener}.
 */
public class ClientHandshakeEvent extends Event {
    private final Player player;
    private final ClientStatus status;

    public ClientHandshakeEvent(Player player, ClientStatus status) {
        super("ClientHandshakeEvent");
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
}
