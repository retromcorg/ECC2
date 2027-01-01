package org.retromc.evolutions.bukkit.voip;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * What the relay needs to know about each online player. Written on the server thread and read on the relay
 * thread, which must never touch the Bukkit API.
 */
public class VoipStateTracker {

    private final ConcurrentMap<UUID, VoipPlayerState> states = new ConcurrentHashMap<>();

    /**
     * Records where the player is, creating their state if they have none. Server thread only.
     */
    public VoipPlayerState track(Player player) {
        VoipPlayerState state = states.computeIfAbsent(player.getUniqueId(), VoipPlayerState::new);
        state.updateFromPlayer(player);
        return state;
    }

    /**
     * @return the state of the player, or null if they are not tracked. Never creates one, so a packet
     * carrying a made up UUID costs nothing.
     */
    public VoipPlayerState get(UUID uuid) {
        return states.get(uuid);
    }

    public void remove(UUID uuid) {
        states.remove(uuid);
    }

    /** Drops the state of everyone who is not in the given set. */
    public void retainAll(Set<UUID> online) {
        states.keySet().retainAll(online);
    }

    public static class VoipPlayerState {

        private final UUID uuid;
        private volatile String worldName;
        private volatile double x;
        private volatile double y;
        private volatile double z;

        // Permissions
        private volatile boolean canTalk = true;
        private volatile boolean canReceive = true;

        // Null until the player has been sent a VOIP offer
        private volatile String authenticationToken;

        public VoipPlayerState(UUID uuid) {
            this.uuid = uuid;
        }

        public UUID getUuid() {
            return uuid;
        }

        public String getWorldName() {
            return worldName;
        }

        public double getX() {
            return x;
        }

        public double getY() {
            return y;
        }

        public double getZ() {
            return z;
        }

        public boolean canTalk() {
            return canTalk;
        }

        public boolean canReceive() {
            return canReceive;
        }

        public String getAuthenticationToken() {
            return authenticationToken;
        }

        public void updateFromPlayer(Player player) {
            Location loc = player.getLocation();
            this.worldName = loc.getWorld().getName();
            this.x = loc.getX();
            this.y = loc.getY();
            this.z = loc.getZ();
        }

        public void setCanTalk(boolean canTalk) {
            this.canTalk = canTalk;
        }

        public void setCanReceive(boolean canReceive) {
            this.canReceive = canReceive;
        }

        public void setAuthenticationToken(String authenticationToken) {
            this.authenticationToken = authenticationToken;
        }
    }

}
