package org.retromc.evolutions.bukkit;

import com.google.gson.JsonObject;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.models.ClientStatus;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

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

}
