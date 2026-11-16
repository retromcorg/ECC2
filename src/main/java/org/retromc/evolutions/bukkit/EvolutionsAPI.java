package org.retromc.evolutions.bukkit;

import com.google.gson.JsonObject;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.cookies.CookieScope;
import org.retromc.evolutions.bukkit.cookies.CookieState;
import org.retromc.evolutions.bukkit.models.ClientStatus;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public interface EvolutionsAPI {

    boolean isBetaEvoClient(UUID playerUUID);

    Optional<ClientStatus> getClientStatus(UUID playerUUID);

    void sfx(Player player, String url, float volume, float pitch);

    void positionalSfx(Location location, String url, float volume, float pitch, double radius);

    void music(Player player, String url, float volume, float pitch, boolean overrideCurrentMusic);

    void positionalMusic(Location location, String url, float volume, float pitch, boolean overrideCurrentMusic, double radius);

    void centerMessage(Player player, String message, Long durationMs);

    /** Mod channels the player's client registered (channel id to version). Empty if none. */
    Map<String, String> getModChannels(UUID playerUUID);

    /** Players currently registered on a mod channel. */
    Set<UUID> getModChannelRegistrants(String channel);

    /**
     * Send a mod channel message from the server to one player. The client receives it with no sender.
     * Listen for {@link org.retromc.evolutions.bukkit.modchannels.events.ModChannelMessageEvent} to receive messages
     * from clients, and {@link org.retromc.evolutions.bukkit.modchannels.events.ModChannelRegistrationEvent} to know
     * when a player starts listening on a channel.
     *
     * @return true if the player is registered on the channel and the message was sent
     */
    boolean sendModMessage(Player player, String channel, JsonObject payload);

    /** Send a mod channel message from the server to every player on the channel. Returns how many received it. */
    int broadcastModMessage(String channel, JsonObject payload);

    /** Send a mod channel message from the server to players on the channel within a radius of a location. Returns how many received it. */
    int broadcastModMessage(String channel, JsonObject payload, Location center, double radius);

    /**
     * Store a cookie on the player's client. Values are at most {@value org.retromc.evolutions.bukkit.cookies.CookieService#MAX_VALUE_CHARS} chars.
     *
     * @param scope     which servers can read it back (null = HOST_PORT)
     * @param state     how long the client keeps it (null = SESSION)
     * @param domain    DOMAIN scope only: the host the player connected with, or a parent of it. Null uses the last two labels of the host.
     * @param expiresAt epoch millis after which the client forgets it, or null for no expiry
     * @return false if the player is not on a client that supports cookies
     * @throws IllegalArgumentException if the key or value break the limits
     */
    boolean setCookie(Player player, String key, String value, CookieScope scope, CookieState state, String domain, Long expiresAt);

    /** Delete a cookie in the given scope (and domain, for DOMAIN scope). */
    boolean deleteCookie(Player player, String key, CookieScope scope, String domain);

    /**
     * Read a cookie back from the player's client. The callback runs on the main thread with the value, or with null if
     * the cookie is missing, the client doesn't answer within 10 seconds, or the player leaves first.
     *
     * @return false if the request could not be sent, in which case the callback is never called
     */
    boolean requestCookie(Player player, String key, Consumer<String> callback);

    /**
     * Tell the player's client to disconnect and join another server. TRANSFER state cookies set before this are
     * readable by that server.
     *
     * @return false if the player is not on a client that supports transfers
     */
    boolean transfer(Player player, String host, int port);

}
