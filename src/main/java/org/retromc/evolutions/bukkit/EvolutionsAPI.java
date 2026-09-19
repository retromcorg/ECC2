package org.retromc.evolutions.bukkit;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.models.ClientStatus;

import java.util.Optional;
import java.util.UUID;

public interface EvolutionsAPI {

    boolean isBetaEvoClient(UUID playerUUID);

    Optional<ClientStatus> getClientStatus(UUID playerUUID);

    void sfx(Player player, String url, float volume, float pitch);

    void positionalSfx(Location location, String url, float volume, float pitch, double radius);

    void music(Player player, String url, float volume, float pitch, boolean overrideCurrentMusic);

    void positionalMusic(Location location, String url, float volume, float pitch, boolean overrideCurrentMusic, double radius);

    void centerMessage(Player player, String message, Long durationMs);

}
