package org.retromc.evolutions.bukkit.platform;

import org.bukkit.event.Listener;

/**
 * Implemented by listeners that handle a custom event from another plugin (BanEvent from JBans,
 * PlayerAuthenticatedEvent from RetroBridge).
 * <p>
 * Poseidon V2 variant: a plain Listener. The V1 variant needs a Poseidon marker interface here.
 */
public interface PlatformCustomListener extends Listener {
}
