package org.retromc.evolutions.bukkit.modchannels.events;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;

import java.util.Collections;
import java.util.List;

/**
 * Fired on the main thread when a Beta Evolutions client sends a message on a mod channel, after the relay's
 * size and scope checks and before it is forwarded to other clients.
 * <p>
 * Plugins can read the payload, replace it with {@link #setPayload}, or cancel the event to stop it being
 * relayed (for example when the server handles that channel itself).
 * <pre>
 * &#64;EventHandler
 * public void onModMessage(ModChannelMessageEvent event) {
 *     if (!event.getChannel().equals("codzombies")) return;
 *     JsonObject payload = event.getPayload();
 *     ...
 * }
 * </pre>
 * <p>
 * Poseidon V1 variant: a legacy named custom event, because V1 has no HandlerList. Listen for it with
 * {@code @EventHandler} on a listener that implements
 * {@code com.legacyminecraft.poseidon.event.PoseidonCustomListener}.
 */
public class ModChannelMessageEvent extends Event implements Cancellable {
    private final Player sender;
    private final String channel;
    private final String scopeType;
    private final Double radius;
    private final List<String> players;
    private JsonObject payload;
    private boolean cancelled;

    public ModChannelMessageEvent(Player sender, String channel, String scopeType, Double radius, List<String> players, JsonObject payload) {
        super("ModChannelMessageEvent");
        this.sender = sender;
        this.channel = channel;
        this.scopeType = scopeType;
        this.radius = radius;
        this.players = players == null ? Collections.<String>emptyList() : Collections.unmodifiableList(players);
        this.payload = payload;
    }

    public Player getSender() {
        return sender;
    }

    public String getChannel() {
        return channel;
    }

    /** ALL, WORLD, RADIUS or PLAYERS (see {@link org.retromc.evolutions.core.events.v1.ModMessageEvent}). */
    public String getScopeType() {
        return scopeType;
    }

    /** Radius in blocks for RADIUS scope, otherwise null. */
    public Double getRadius() {
        return radius;
    }

    /** Target usernames for PLAYERS scope, otherwise empty. */
    public List<String> getPlayers() {
        return players;
    }

    /** The JSON payload. Changes made to it are relayed. */
    public JsonObject getPayload() {
        return payload;
    }

    /** Replace the payload that is relayed to other clients. */
    public void setPayload(JsonObject payload) {
        this.payload = payload == null ? new JsonObject() : payload;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancelling stops the message being relayed to other clients. */
    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
