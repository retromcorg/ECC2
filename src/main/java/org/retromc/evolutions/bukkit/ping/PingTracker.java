package org.retromc.evolutions.bukkit.ping;

import com.legacyminecraft.poseidon.network.connection.PlayerConnection;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.models.ClientStatus;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;
import org.retromc.evolutions.core.utils.SemVer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

public class PingTracker {

    private static final String MIN_PING_VERSION = "2.0.3";
    private static final double SMOOTHING_ALPHA = 0.20d;

    private final EvolutionClientControl plugin;
    private final Map<UUID, PingState> states = new ConcurrentHashMap<>();

    public PingTracker(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    public void sendPings() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!isPingSupportedClient(player)) {
                continue;
            }

            PlayerConnection connection = player.getConnection();
            if (connection == null) {
                continue;
            }

            long nowNanos = System.nanoTime();
            connection.sendPacket(new Packet222Ping(nowNanos));
        }
    }

    public void handlePingResponse(Player player, Packet222Ping packet) {
        long nowNanos = System.nanoTime();
        long sentNanos = packet.time;
        if (sentNanos <= 0L || sentNanos > nowNanos) {
            return;
        }

        double rttMs = (nowNanos - sentNanos) / 1_000_000.0d;
        if (rttMs < 0d || rttMs > 60_000d) {
            return;
        }

        // Subtract 20ms to account for sync tasks
        rttMs = Math.max(0d, rttMs - 20d);

        UUID uuid = player.getUniqueId();
        PingState state = states.get(uuid);
        if (state == null) {
            state = new PingState();
            states.put(uuid, state);
        }

        state.lastRawPingMs = rttMs;
        if (!state.hasSmoothedPing) {
            state.smoothedPingMs = rttMs;
            state.hasSmoothedPing = true;
        } else {
            state.smoothedPingMs = (SMOOTHING_ALPHA * rttMs) + ((1.0d - SMOOTHING_ALPHA) * state.smoothedPingMs);
        }
        state.lastUpdatedAtMs = System.currentTimeMillis();
    }

    public long getSmoothedPingMs(UUID playerUuid) {
        PingState state = states.get(playerUuid);
        if (state == null || !state.hasSmoothedPing) {
            return 0L;
        }
        return Math.round(state.smoothedPingMs);
    }

    public void clear(UUID playerUuid) {
        states.remove(playerUuid);
    }

    private boolean isPingSupportedClient(Player player) {
        ClientStatus status = plugin.getClientStatuses().get(player.getUniqueId());
        if (status == null || !status.isBetaEvolutions()) {
            return false;
        }

        String normalizedVersion = normalizeSemVer(status.getVersion());
        SemVer.Result result = SemVer.compare(normalizedVersion, MIN_PING_VERSION);
        return result == SemVer.Result.SAME || result == SemVer.Result.NEWER || result == SemVer.Result.UNKNOWN;
    }

    private String normalizeSemVer(String version) {
        if (version == null) {
            return null;
        }

        String normalized = version.trim().toLowerCase();
        int suffixIndex = normalized.indexOf('-');
        if (suffixIndex > -1) {
            normalized = normalized.substring(0, suffixIndex);
        }
        return normalized;
    }

    private static class PingState {
        private double lastRawPingMs;
        private double smoothedPingMs;
        private boolean hasSmoothedPing;
        private long lastUpdatedAtMs;
    }
}
