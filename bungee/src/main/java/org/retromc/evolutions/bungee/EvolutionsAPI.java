package org.retromc.evolutions.bungee;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.retromc.evolutions.core.cookies.CookieScope;
import org.retromc.evolutions.core.cookies.CookieState;
import org.retromc.evolutions.bungee.models.ClientStatus;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public interface EvolutionsAPI {

    boolean isBetaEvoClient(UUID playerUUID);

    Optional<ClientStatus> getClientStatus(UUID playerUUID);

    /**
     * Store a cookie on the player's client. Values are at most {@value org.retromc.evolutions.bungee.cookies.CookieService#MAX_VALUE_CHARS} chars.
     *
     * @param scope     which servers can read it back (null = HOST_PORT)
     * @param state     how long the client keeps it (null = SESSION)
     * @param domain    DOMAIN scope only: the host the player connected with, or a parent of it. Null uses the last two labels of the host.
     * @param expiresAt epoch millis after which the client forgets it, or null for no expiry
     * @return false if the player is not on a client that supports cookies
     * @throws IllegalArgumentException if the key or value break the limits
     */
    boolean setCookie(ProxiedPlayer player, String key, String value, CookieScope scope, CookieState state, String domain, Long expiresAt);

    /** Delete a cookie in the given scope (and domain, for DOMAIN scope). */
    boolean deleteCookie(ProxiedPlayer player, String key, CookieScope scope, String domain);

    /**
     * Read a cookie back from the player's client. The callback runs on a proxy thread (a netty event loop or the
     * scheduler) with the value, or with null if the cookie is missing, the client doesn't answer within 10 seconds,
     * or the player leaves first.
     *
     * @return false if the request could not be sent, in which case the callback is never called
     */
    boolean requestCookie(ProxiedPlayer player, String key, Consumer<String> callback);

}
