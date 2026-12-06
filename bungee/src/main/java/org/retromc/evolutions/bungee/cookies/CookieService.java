package org.retromc.evolutions.bungee.cookies;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.scheduler.ScheduledTask;
import org.retromc.evolutions.bungee.EvolutionClientControlBungee;
import org.retromc.evolutions.core.cookies.CookieRules;
import org.retromc.evolutions.core.cookies.CookieScope;
import org.retromc.evolutions.core.cookies.CookieState;
import org.retromc.evolutions.core.events.v1.CookieRequestEvent;
import org.retromc.evolutions.core.events.v1.CookieResponseEvent;
import org.retromc.evolutions.core.events.v1.CookieStoreEvent;
import org.retromc.evolutions.core.protocol.FeatureVersions;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Stores cookies on Beta Evolutions clients and reads them back.
 * Thread safe: the proxy has no main thread, so the state is guarded by this object's lock.
 */
public class CookieService {

    /** Clients older than this disconnect on the cookie and transfer event types. */
    public static final String MIN_CLIENT_VERSION = FeatureVersions.COOKIES;

    /** Same limits the client enforces. */
    public static final Pattern KEY = CookieRules.KEY_PATTERN;
    public static final int MAX_VALUE_CHARS = CookieRules.MAX_VALUE_CHARS;

    private static final long REQUEST_TIMEOUT_SECONDS = 10L;

    private static final class Pending {
        final Consumer<String> callback;
        final ScheduledTask timeoutTask;

        Pending(Consumer<String> callback, ScheduledTask timeoutTask) {
            this.callback = callback;
            this.timeoutTask = timeoutTask;
        }
    }

    private final EvolutionClientControlBungee plugin;
    private final Map<UUID, Map<Integer, Pending>> pending = new HashMap<UUID, Map<Integer, Pending>>();
    // Negative, so they never clash with the positive ids a backend ECC uses on the same client
    private int nextRequestId = -1;

    public CookieService(EvolutionClientControlBungee plugin) {
        this.plugin = plugin;
    }

    public boolean setCookie(ProxiedPlayer player, String key, String value, CookieScope scope, CookieState state, String domain, Long expiresAt) {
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

    public boolean deleteCookie(ProxiedPlayer player, String key, CookieScope scope, String domain) {
        return setCookie(player, key, null, scope, CookieState.SESSION, domain, null);
    }

    /**
     * Asks the client for a cookie. The callback runs on a proxy thread with the value, or with null if the cookie
     * is missing, the client does not answer within 10 seconds, or the player leaves first.
     *
     * @return false if the request could not be sent (the callback is not called)
     */
    public synchronized boolean requestCookie(final ProxiedPlayer player, String key, Consumer<String> callback) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid cookie key: " + key);
        }
        if (callback == null) {
            throw new IllegalArgumentException("callback is null");
        }
        final UUID uuid = player.getUniqueId();
        final int requestId = nextRequestId--;
        if (nextRequestId == Integer.MIN_VALUE) {
            nextRequestId = -1;
        }

        // The lock is held until the request is registered, so a fast response waits for it in handleResponse
        if (!plugin.getEventTasks().sendPacket(player, new CookieRequestEvent(requestId, key), MIN_CLIENT_VERSION, true)) {
            return false;
        }

        ScheduledTask task = plugin.getProxy().getScheduler().schedule(plugin, () -> {
            Pending p = remove(uuid, requestId);
            if (p != null) {
                plugin.debugLogger(Level.INFO, "Cookie request " + requestId + " to " + player.getName() + " timed out.");
                complete(p, null);
            }
        }, REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS);

        Map<Integer, Pending> forPlayer = pending.get(uuid);
        if (forPlayer == null) {
            forPlayer = new HashMap<Integer, Pending>();
            pending.put(uuid, forPlayer);
        }
        forPlayer.put(requestId, new Pending(callback, task));
        return true;
    }

    /**
     * @return false if the response does not answer one of the proxy's requests, so it belongs to a backend ECC
     */
    public boolean handleResponse(UUID uuid, CookieResponseEvent event) {
        Pending p = remove(uuid, event.requestId);
        if (p == null) {
            return false;
        }
        p.timeoutTask.cancel();
        complete(p, event.value);
        return true;
    }

    public synchronized boolean hasPending(UUID uuid) {
        return pending.containsKey(uuid);
    }

    /** Player disconnected. Pending requests complete with null. */
    public void onSessionEnd(UUID uuid) {
        Map<Integer, Pending> forPlayer;
        synchronized (this) {
            forPlayer = pending.remove(uuid);
        }
        if (forPlayer == null) {
            return;
        }
        Iterator<Pending> it = forPlayer.values().iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            p.timeoutTask.cancel();
            complete(p, null);
        }
    }

    private synchronized Pending remove(UUID uuid, int requestId) {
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
