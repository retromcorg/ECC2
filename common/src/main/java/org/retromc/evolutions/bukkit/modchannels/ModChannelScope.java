package org.retromc.evolutions.bukkit.modchannels;

import org.retromc.evolutions.core.events.v1.ModMessageEvent;
import org.retromc.evolutions.core.modchannels.ModChannelRules;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure rules for mod channels, kept free of Bukkit types so they can be unit tested.
 */
public final class ModChannelScope {

    public static final Pattern CHANNEL_ID = ModChannelRules.CHANNEL_ID_PATTERN;
    public static final int MAX_PLAYERS_IN_SCOPE = 100;

    private ModChannelScope() {
    }

    public static boolean isValidChannelId(String id) {
        return id != null && CHANNEL_ID.matcher(id).matches();
    }

    /** Returns null if the scope is valid, otherwise the reason it was rejected. */
    public static String validate(String type, Double radius, List<String> players) {
        if (ModMessageEvent.SCOPE_ALL.equals(type) || ModMessageEvent.SCOPE_WORLD.equals(type)) {
            return null;
        }
        if (ModMessageEvent.SCOPE_RADIUS.equals(type)) {
            // No upper limit: a client can already reach the whole world with WORLD scope
            if (radius == null || radius.isNaN() || radius <= 0) return "missing or invalid radius";
            return null;
        }
        if (ModMessageEvent.SCOPE_PLAYERS.equals(type)) {
            if (players == null || players.isEmpty()) return "no players listed";
            if (players.size() > MAX_PLAYERS_IN_SCOPE) return "too many players listed";
            return null;
        }
        return "unknown scope type " + type;
    }

    /**
     * Whether a receiver is in scope. Assumes {@link #validate} passed.
     *
     * @param sameWorld       sender and receiver are in the same world
     * @param distanceSquared squared distance between them (only used when sameWorld)
     */
    public static boolean matches(String type, Double radius, List<String> players, String receiverName, boolean sameWorld, double distanceSquared) {
        if (ModMessageEvent.SCOPE_ALL.equals(type)) {
            return true;
        }
        if (ModMessageEvent.SCOPE_WORLD.equals(type)) {
            return sameWorld;
        }
        if (ModMessageEvent.SCOPE_RADIUS.equals(type)) {
            return sameWorld && distanceSquared <= radius * radius;
        }
        if (ModMessageEvent.SCOPE_PLAYERS.equals(type)) {
            for (String name : players) {
                if (name != null && name.equalsIgnoreCase(receiverName)) {
                    return true;
                }
            }
        }
        return false;
    }
}
