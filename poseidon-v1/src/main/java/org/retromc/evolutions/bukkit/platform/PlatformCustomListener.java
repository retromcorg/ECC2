package org.retromc.evolutions.bukkit.platform;

import com.legacyminecraft.poseidon.event.PoseidonCustomListener;

/**
 * Implemented by listeners that handle a custom event from another plugin (BanEvent from JBans,
 * PlayerAuthenticatedEvent from RetroBridge).
 * <p>
 * Poseidon V1 variant: V1 only delivers custom events to {@code @EventHandler} methods on a
 * PoseidonCustomListener. On a plain Listener the handler is dropped at registration.
 */
public interface PlatformCustomListener extends PoseidonCustomListener {
}
