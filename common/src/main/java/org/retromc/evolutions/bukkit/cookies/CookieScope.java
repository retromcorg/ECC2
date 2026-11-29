package org.retromc.evolutions.bukkit.cookies;

/** Which servers can read a cookie back, based on the address the player connected with. */
public enum CookieScope {
    /** The host and every host under the cookie's domain, on any port. */
    DOMAIN,
    /** The exact host, on any port. */
    HOST,
    /** The exact host and port. */
    HOST_PORT
}
