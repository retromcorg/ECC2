//Util class by @Garsoon
package org.retromc.evolutions.bukkit.voip;

public class MutedPlayer {
    private final String playerName;
    private final long muteTime;
    private final long duration;

    /**
     * @param duration length of the mute in milliseconds, or 0 for a permanent mute
     */
    public MutedPlayer(String playerName, long muteTime, long duration) {
        this.playerName = playerName;
        this.muteTime = muteTime;
        this.duration = duration;
    }

    public String getPlayerName() {
        return playerName;
    }

    public long getMuteTime() {
        return muteTime;
    }

    public long getDuration() {
        return duration;
    }

    public boolean isExpired() {
        return duration != 0 && System.currentTimeMillis() > (muteTime + duration);
    }
}
