package org.retromc.evolutions.bukkit.cookies;

/** How long the client keeps a cookie. */
public enum CookieState {
    /** Until the player disconnects. */
    SESSION,
    /** Saved on the player's machine until it expires or is deleted. */
    PERSISTENT,
    /** Carried over a server transfer, readable by the destination server only, then dropped when the player leaves it. */
    TRANSFER
}
