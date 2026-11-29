package org.retromc.evolutions.bukkit.modchannels.events;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Fired on the main thread when the set of mod channels a player's client listens on changes: on registration,
 * when a mod registers or unregisters a channel, and with everything removed when the player quits.
 * <p>
 * Use it to send initial state to a client as soon as it can receive a channel, for example with
 * {@link org.retromc.evolutions.bukkit.EvolutionsAPI#sendModMessage}.
 * <p>
 * Poseidon V1 variant: a legacy named custom event, because V1 has no HandlerList. Listen for it with
 * {@code @EventHandler} on a listener that implements
 * {@code com.legacyminecraft.poseidon.event.PoseidonCustomListener}.
 */
public class ModChannelRegistrationEvent extends Event {
    private final Player player;
    private final Map<String, String> added;
    private final Set<String> removed;

    public ModChannelRegistrationEvent(Player player, Map<String, String> added, Set<String> removed) {
        super("ModChannelRegistrationEvent");
        this.player = player;
        this.added = Collections.unmodifiableMap(added);
        this.removed = Collections.unmodifiableSet(removed);
    }

    public Player getPlayer() {
        return player;
    }

    /** Channels newly registered, or re-registered with a different version (channel id to version). */
    public Map<String, String> getAdded() {
        return added;
    }

    /** Channels no longer registered. */
    public Set<String> getRemoved() {
        return removed;
    }
}
