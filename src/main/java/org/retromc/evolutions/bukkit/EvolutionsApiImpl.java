package org.retromc.evolutions.bukkit;

import com.google.gson.JsonObject;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.models.ClientStatus;
import org.retromc.evolutions.core.events.v1.CenterMessageEvent;
import org.retromc.evolutions.core.events.v1.SoundFromURLEvent;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class EvolutionsApiImpl implements EvolutionsAPI {

    private final EvolutionClientControl plugin;

    EvolutionsApiImpl(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean isBetaEvoClient(UUID playerUUID) {
        ClientStatus status = plugin.getClientStatuses().get(playerUUID);
        return status != null && status.isBetaEvolutions();
    }

    @Override
    public Optional<ClientStatus> getClientStatus(UUID playerUUID) {
        return Optional.ofNullable(plugin.getClientStatuses().get(playerUUID));
    }

    @Override
    public void sfx(Player player, String url, float volume, float pitch) {
        if (!isBetaEvoClient(player.getUniqueId())) return;
        SoundFromURLEvent ev = SoundFromURLEvent.sfx(url, volume, pitch);
        plugin.getEventTasks().sendPacket(player, ev);
    }

    @Override
    public void positionalSfx(Location location, String url, float volume, float pitch, double radius) {
        SoundFromURLEvent ev = SoundFromURLEvent.positionalSfx(
                url, volume, pitch,
                location.getX(), location.getY(), location.getZ()
        );

        for (Player p : location.getWorld().getPlayers()) {
            if (!isBetaEvoClient(p.getUniqueId())) continue;
            if (isWithinRadius(location, p.getLocation(), radius)) {
                plugin.getEventTasks().sendPacket(p, ev);
            }
        }
    }

    @Override
    public void music(Player player, String url, float volume, float pitch, boolean overrideCurrentMusic) {
        if (!isBetaEvoClient(player.getUniqueId())) return;
        SoundFromURLEvent ev = SoundFromURLEvent.music(url, volume, pitch, overrideCurrentMusic);
        plugin.getEventTasks().sendPacket(player, ev);
    }

    @Override
    public void positionalMusic(Location location, String url, float volume, float pitch, boolean overrideCurrentMusic, double radius) {
        SoundFromURLEvent ev = SoundFromURLEvent.positionalMusic(
                url, volume, pitch,
                location.getX(), location.getY(), location.getZ(),
                overrideCurrentMusic
        );

        for (Player p : location.getWorld().getPlayers()) {
            if (!isBetaEvoClient(p.getUniqueId())) continue;
            if (isWithinRadius(location, p.getLocation(), radius)) {
                plugin.getEventTasks().sendPacket(p, ev);
            }
        }
    }

    @Override
    public void centerMessage(Player player, String message, Long durationMs) {
        if (!isBetaEvoClient(player.getUniqueId())) return;
        CenterMessageEvent ev = new CenterMessageEvent(message, durationMs);
        plugin.getEventTasks().sendPacket(player, ev, "2.0.3", true);
    }

    @Override
    public Map<String, String> getModChannels(UUID playerUUID) {
        return plugin.getModChannelRelay().getRegisteredChannels(playerUUID);
    }

    @Override
    public Set<UUID> getModChannelRegistrants(String channel) {
        return plugin.getModChannelRelay().getRegistrants(channel);
    }

    @Override
    public boolean sendModMessage(Player player, String channel, JsonObject payload) {
        return plugin.getModChannelRelay().sendFromServer(player, channel, payload);
    }

    @Override
    public int broadcastModMessage(String channel, JsonObject payload) {
        return plugin.getModChannelRelay().broadcastFromServer(channel, payload);
    }

    @Override
    public int broadcastModMessage(String channel, JsonObject payload, Location center, double radius) {
        return plugin.getModChannelRelay().broadcastFromServer(channel, payload, center, radius);
    }

    private static boolean isWithinRadius(Location a, Location b, double radius) {
        if (!a.getWorld().equals(b.getWorld())) return false;
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return (dx * dx + dy * dy + dz * dz) <= (radius * radius);
    }
}
