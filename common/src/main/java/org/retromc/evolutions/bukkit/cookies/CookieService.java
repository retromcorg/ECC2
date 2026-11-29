package org.retromc.evolutions.bukkit.cookies;

import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.core.cookies.CookieRules;
import org.retromc.evolutions.core.cookies.CookieScope;
import org.retromc.evolutions.core.cookies.CookieState;
import org.retromc.evolutions.core.events.v1.CookieRequestEvent;
import org.retromc.evolutions.core.events.v1.CookieResponseEvent;
import org.retromc.evolutions.core.events.v1.CookieStoreEvent;
import org.retromc.evolutions.core.events.v1.TransferEvent;
import org.retromc.evolutions.core.protocol.FeatureVersions;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Stores cookies on Beta Evolutions clients, reads them back, and transfers players to other servers.
 * Main thread only.
 */
public class CookieService {

    /** Clients older than this disconnect on the cookie and transfer event types. */
    public static final String MIN_CLIENT_VERSION = FeatureVersions.COOKIES;

    /** Same limits the client enforces. */
    public static final Pattern KEY = CookieRules.KEY_PATTERN;
    public static final int MAX_VALUE_CHARS = CookieRules.MAX_VALUE_CHARS;

    private static final long REQUEST_TIMEOUT_TICKS = 200L; // 10 seconds

    private static final class Pending {
        final Consumer<String> callback;
        final int timeoutTask;

        Pending(Consumer<String> callback, int timeoutTask) {
            this.callback = callback;
            this.timeoutTask = timeoutTask;
        }
    }

    private final EvolutionClientControl plugin;
    private final Map<UUID, Map<Integer, Pending>> pending = new HashMap<UUID, Map<Integer, Pending>>();
    private int nextRequestId = 1;

    public CookieService(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    public boolean setCookie(Player player, String key, String value, CookieScope scope, CookieState state, String domain, Long expiresAt) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid cookie key: " + key);
        }
        if (value != null && value.length() > MAX_VALUE_CHARS) {
            throw new IllegalArgumentException("Cookie value is " + value.length() + " chars, limit is " + MAX_VALUE_CHARS);
        }
        CookieStoreEvent event = new CookieStoreEvent(key, value,
                (scope != null ? scope : CookieScope.HOST_PORT).name(),
                (state != null ? state : CookieState.SESSION).name(),
                domain, expiresAt);
        return plugin.getEventTasks().sendPacket(player, event, MIN_CLIENT_VERSION, true);
    }

    public boolean deleteCookie(Player player, String key, CookieScope scope, String domain) {
        return setCookie(player, key, null, scope, CookieState.SESSION, domain, null);
    }

    /**
     * Asks the client for a cookie. The callback runs on the main thread with the value, or with null if the cookie
     * is missing, the client does not answer within 10 seconds, or the player leaves first.
     *
     * @return false if the request could not be sent (the callback is not called)
     */
    public boolean requestCookie(final Player player, String key, Consumer<String> callback) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid cookie key: " + key);
        }
        if (callback == null) {
            throw new IllegalArgumentException("callback is null");
        }
        final UUID uuid = player.getUniqueId();
        final int requestId = nextRequestId++;
        if (nextRequestId == Integer.MAX_VALUE) {
            nextRequestId = 1;
        }

        if (!plugin.getEventTasks().sendPacket(player, new CookieRequestEvent(requestId, key), MIN_CLIENT_VERSION, true)) {
            return false;
        }

        int task = plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, () -> {
            Pending p = remove(uuid, requestId);
            if (p != null) {
                plugin.debugLogger(Level.INFO, "Cookie request " + requestId + " to " + player.getName() + " timed out.");
                complete(p, null);
            }
        }, REQUEST_TIMEOUT_TICKS);

        Map<Integer, Pending> forPlayer = pending.get(uuid);
        if (forPlayer == null) {
            forPlayer = new HashMap<Integer, Pending>();
            pending.put(uuid, forPlayer);
        }
        forPlayer.put(requestId, new Pending(callback, task));
        return true;
    }

    public boolean transfer(Player player, String host, int port) {
        if (host == null || host.trim().isEmpty()) {
            throw new IllegalArgumentException("host is empty");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid port: " + port);
        }
        return plugin.getEventTasks().sendPacket(player, new TransferEvent(host.trim(), port), MIN_CLIENT_VERSION, true);
    }

    public void handleResponse(Player player, CookieResponseEvent event) {
        Pending p = remove(player.getUniqueId(), event.requestId);
        if (p == null) {
            plugin.debugLogger(Level.INFO, "Unexpected cookie response " + event.requestId + " from " + player.getName() + ".");
            return;
        }
        plugin.getServer().getScheduler().cancelTask(p.timeoutTask);
        complete(p, event.value);
    }

    /** Player quit, or the client ended Beta Evolutions communication. Pending requests complete with null. */
    public void onSessionEnd(Player player) {
        Map<Integer, Pending> forPlayer = pending.remove(player.getUniqueId());
        if (forPlayer == null) {
            return;
        }
        Iterator<Pending> it = forPlayer.values().iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            plugin.getServer().getScheduler().cancelTask(p.timeoutTask);
            complete(p, null);
        }
    }

    private Pending remove(UUID uuid, int requestId) {
        Map<Integer, Pending> forPlayer = pending.get(uuid);
        if (forPlayer == null) {
            return null;
        }
        Pending p = forPlayer.remove(requestId);
        if (forPlayer.isEmpty()) {
            pending.remove(uuid);
        }
        return p;
    }

    private void complete(Pending p, String value) {
        try {
            p.callback.accept(value);
        }
        catch (Exception e) {
            plugin.logger(Level.WARNING, "Cookie callback threw: " + e);
            e.printStackTrace();
        }
    }
}
