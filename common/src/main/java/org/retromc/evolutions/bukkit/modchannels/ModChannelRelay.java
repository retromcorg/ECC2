package org.retromc.evolutions.bukkit.modchannels;

import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.Config;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.integration.IntegrationManager;
import org.retromc.evolutions.bukkit.modchannels.events.ModChannelMessageEvent;
import org.retromc.evolutions.bukkit.modchannels.events.ModChannelRegistrationEvent;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.core.events.v1.ModChannelPeersEvent;
import org.retromc.evolutions.core.events.v1.ModChannelRegisterEvent;
import org.retromc.evolutions.core.events.v1.ModChannelsAvailableEvent;
import org.retromc.evolutions.core.events.v1.ModMessageEvent;
import org.retromc.evolutions.core.privileges.ClientPrivilege;
import org.retromc.evolutions.core.protocol.FeatureVersions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Relays mod channel messages between Beta Evolutions clients.
 * <p>
 * Clients register any channel ids they like (no server-side allowlist). Messages are forwarded, with the sender
 * stamped by the server, to other players registered on the same channel and inside the requested scope.
 * The payload is never interpreted. All state is touched on the main thread only.
 */
public class ModChannelRelay {

    /** First client release that understands the mod channel events. Older clients must never receive them. */
    public static final String MIN_CLIENT_VERSION = FeatureVersions.MOD_CHANNELS;

    public static final String PERMISSION = "evolutions.client.modchannels";

    private static final long DROP_LOG_INTERVAL_NANOS = 60_000_000_000L;

    private final EvolutionClientControl plugin;

    private final boolean enabled;
    private final int maxChannels;
    private final int maxPayloadChars;

    private final Set<UUID> offered = new HashSet<UUID>();
    private final Map<UUID, Map<String, String>> registrations = new HashMap<UUID, Map<String, String>>();
    private final Map<UUID, Long> lastDropLog = new HashMap<UUID, Long>();

    public ModChannelRelay(EvolutionClientControl plugin) {
        this.plugin = plugin;
        Config config = plugin.getConfig();
        this.enabled = config.getConfigBoolean("settings.mod-channels.enabled.value");
        this.maxChannels = config.getConfigInteger("settings.mod-channels.max-channels-per-player.value");
        this.maxPayloadChars = config.getConfigInteger("settings.mod-channels.max-payload-chars.value");
    }

    public boolean isEnabled() {
        return enabled;
    }

    // ---------------------------------------------------------------- lifecycle

    /** Called once the client's handshake has been accepted. */
    public void onClientReady(Player player) {
        if (!enabled) {
            return;
        }
        if (!(player.hasPermission(PERMISSION) || player.isOp() || player.hasPermission("evolutions.client.admin"))) {
            plugin.debugLogger(Level.INFO, player.getName() + " lacks " + PERMISSION + "; mod channels not offered.");
            return;
        }
        ModChannelsAvailableEvent event = new ModChannelsAvailableEvent(maxChannels, maxPayloadChars);
        // Unknown versions are local dev builds (CI always writes version.txt), so offer to them too,
        // matching the typing and center message gates
        if (plugin.getEventTasks().sendPacket(player, event, MIN_CLIENT_VERSION, true)) {
            offered.add(player.getUniqueId());
        }
    }

    /** Player quit, or the client said it is ending Beta Evolutions communication. */
    public void onSessionEnd(Player player) {
        UUID uuid = player.getUniqueId();
        offered.remove(uuid);
        lastDropLog.remove(uuid);
        Map<String, String> old = registrations.remove(uuid);
        if (old != null) {
            for (String channel : old.keySet()) {
                broadcastPeers(channel);
            }
            Bukkit.getPluginManager().callEvent(new ModChannelRegistrationEvent(player, Collections.<String, String>emptyMap(), new HashSet<String>(old.keySet())));
        }
    }

    // ---------------------------------------------------------------- inbound events

    public void handleRegister(Player player, ModChannelRegisterEvent event) {
        UUID uuid = player.getUniqueId();
        if (!offered.contains(uuid)) {
            return;
        }

        Map<String, String> next = new LinkedHashMap<String, String>();
        for (ModChannelRegisterEvent.Channel channel : event.channels) {
            if (!ModChannelScope.isValidChannelId(channel.id)) {
                drop(player, "invalid channel id '" + channel.id + "'");
                continue;
            }
            if (next.size() >= maxChannels) {
                drop(player, "registered more than " + maxChannels + " channels");
                break;
            }
            next.put(channel.id, channel.version == null ? "" : channel.version);
        }

        Map<String, String> old = registrations.get(uuid);
        if (old == null) {
            old = Collections.emptyMap();
        }
        if (next.isEmpty()) {
            registrations.remove(uuid);
        } else {
            registrations.put(uuid, next);
        }

        Map<String, String> added = new LinkedHashMap<String, String>();
        Set<String> removed = new HashSet<String>();
        for (Map.Entry<String, String> e : next.entrySet()) {
            if (!e.getValue().equals(old.get(e.getKey()))) {
                added.put(e.getKey(), e.getValue());
            }
        }
        for (String channel : old.keySet()) {
            if (!next.containsKey(channel)) {
                removed.add(channel);
            }
        }
        for (String channel : added.keySet()) {
            broadcastPeers(channel);
        }
        for (String channel : removed) {
            broadcastPeers(channel);
        }
        if (!added.isEmpty() || !removed.isEmpty()) {
            Bukkit.getPluginManager().callEvent(new ModChannelRegistrationEvent(player, added, removed));
        }
    }

    public void handleMessage(Player sender, ModMessageEvent event) {
        UUID uuid = sender.getUniqueId();
        Map<String, String> own = registrations.get(uuid);
        if (own == null || event.channel == null || !own.containsKey(event.channel)) {
            drop(sender, "message on unregistered channel '" + event.channel + "'");
            return;
        }
        String payloadJson = event.payload == null ? "{}" : event.payload.toString();
        if (payloadJson.length() > maxPayloadChars) {
            drop(sender, "payload of " + payloadJson.length() + " chars above max " + maxPayloadChars);
            return;
        }
        String scopeError = ModChannelScope.validate(event.scopeType, event.radius, event.players);
        if (scopeError != null) {
            drop(sender, scopeError);
            return;
        }

        // Let plugins observe, rewrite or consume the message before it is relayed
        ModChannelMessageEvent pluginEvent = new ModChannelMessageEvent(sender, event.channel, event.scopeType, event.radius, event.players,
                event.payload == null ? new JsonObject() : event.payload);
        Bukkit.getPluginManager().callEvent(pluginEvent);
        if (pluginEvent.isCancelled()) {
            return;
        }

        ModMessageEvent relayed = ModMessageEvent.relayed(event.channel, sender.getName(), uuid.toString(), pluginEvent.getPayload());
        Packet221JsonEvent packet = null; // encoded once, on the first recipient, and shared by all of them
        Location from = sender.getLocation();

        for (Map.Entry<UUID, Map<String, String>> entry : registrations.entrySet()) {
            if (entry.getKey().equals(uuid) || !entry.getValue().containsKey(event.channel)) {
                continue;
            }
            Player receiver = Bukkit.getServer().getPlayer(entry.getKey());
            if (receiver == null || !receiver.isOnline() || !canSee(receiver, sender)) {
                continue;
            }
            Location to = receiver.getLocation();
            boolean sameWorld = from.getWorld() != null && to.getWorld() != null && from.getWorld().getName().equals(to.getWorld().getName());
            double distSq = sameWorld ? from.distanceSquared(to) : Double.MAX_VALUE;
            if (ModChannelScope.matches(event.scopeType, event.radius, event.players, receiver.getName(), sameWorld, distSq)) {
                if (packet == null) {
                    packet = new Packet221JsonEvent(relayed);
                }
                plugin.getEventTasks().sendEncodedPacket(receiver, packet, ModMessageEvent.TYPE);
            }
        }
    }

    // ---------------------------------------------------------------- plugin sending

    /**
     * Send a server-originated message to one player on a channel. The client sees no sender
     * ({@code ModMessage.isFromServer()}). Plugins are trusted, so the client payload limit is not applied,
     * but the payload must stay under the 256000 char packet limit.
     *
     * @return true if the player is registered on the channel and the message was sent
     */
    public boolean sendFromServer(Player player, String channel, JsonObject payload) {
        if (!isRegistered(player, channel)) {
            return false;
        }
        return plugin.getEventTasks().sendEncodedPacket(player, serverPacket(channel, payload), ModMessageEvent.TYPE);
    }

    private boolean isRegistered(Player player, String channel) {
        if (player == null || channel == null || !player.isOnline()) {
            return false;
        }
        Map<String, String> own = registrations.get(player.getUniqueId());
        return own != null && own.containsKey(channel);
    }

    private static Packet221JsonEvent serverPacket(String channel, JsonObject payload) {
        return new Packet221JsonEvent(ModMessageEvent.relayed(channel, null, null, payload == null ? new JsonObject() : payload));
    }

    /** Send a server-originated message to every player registered on the channel. Returns how many received it. */
    public int broadcastFromServer(String channel, JsonObject payload) {
        return broadcastFromServer(channel, payload, null, 0);
    }

    /**
     * Send a server-originated message to players registered on the channel within {@code radius} blocks of
     * {@code center} (same world). A null center means everyone on the channel. Returns how many received it.
     */
    public int broadcastFromServer(String channel, JsonObject payload, Location center, double radius) {
        int sent = 0;
        double radiusSq = radius * radius;
        Packet221JsonEvent packet = null; // encoded once, on the first recipient
        for (UUID uuid : getRegistrants(channel)) {
            Player p = Bukkit.getServer().getPlayer(uuid);
            if (p == null || !p.isOnline()) {
                continue;
            }
            if (center != null) {
                Location loc = p.getLocation();
                if (center.getWorld() == null || loc.getWorld() == null || !center.getWorld().getName().equals(loc.getWorld().getName())
                        || center.distanceSquared(loc) > radiusSq) {
                    continue;
                }
            }
            if (!isRegistered(p, channel)) {
                continue;
            }
            if (packet == null) {
                packet = serverPacket(channel, payload);
            }
            if (plugin.getEventTasks().sendEncodedPacket(p, packet, ModMessageEvent.TYPE)) {
                sent++;
            }
        }
        return sent;
    }

    // ---------------------------------------------------------------- read-only API for add-ons

    /** Channels a player is registered on (channel id to version). Empty if none. */
    public Map<String, String> getRegisteredChannels(UUID uuid) {
        Map<String, String> map = registrations.get(uuid);
        return map == null ? Collections.<String, String>emptyMap() : Collections.unmodifiableMap(map);
    }

    /** Players registered on a channel. */
    public Set<UUID> getRegistrants(String channel) {
        Set<UUID> result = new HashSet<UUID>();
        for (Map.Entry<UUID, Map<String, String>> entry : registrations.entrySet()) {
            if (entry.getValue().containsKey(channel)) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- internals

    /** Send every registrant of a channel the list of the other registrants they can see. */
    private void broadcastPeers(String channel) {
        List<Player> registrants = new ArrayList<Player>();
        for (UUID uuid : getRegistrants(channel)) {
            Player p = Bukkit.getServer().getPlayer(uuid);
            if (p != null && p.isOnline()) {
                registrants.add(p);
            }
        }
        for (Player receiver : registrants) {
            List<ModChannelPeersEvent.Peer> peers = new ArrayList<ModChannelPeersEvent.Peer>();
            for (Player other : registrants) {
                if (other == receiver || !canSee(receiver, other)) {
                    continue;
                }
                String version = registrations.get(other.getUniqueId()).get(channel);
                peers.add(new ModChannelPeersEvent.Peer(other.getName(), other.getUniqueId().toString(), version));
            }
            plugin.getEventTasks().sendPacket(receiver, new ModChannelPeersEvent(channel, peers));
        }
    }

    /** Vanished or fake-quit players are only visible to staff who can see vanished players. */
    private boolean canSee(Player receiver, Player subject) {
        if (!receiver.canSee(subject)) {
            return false;
        }
        IntegrationManager integrations = plugin.getIntegrationManager();
        if (integrations == null) {
            return true;
        }
        UUID id = subject.getUniqueId();
        if (integrations.isVanished(id) || integrations.isFakeQuit(id)) {
            return receiver.hasPermission(ClientPrivilege.VANISH.getPermissionNode()) || receiver.isOp() || receiver.hasPermission("evolutions.client.admin");
        }
        return true;
    }

    private void drop(Player player, String reason) {
        long now = System.nanoTime();
        Long last = lastDropLog.get(player.getUniqueId());
        if (last == null || now - last > DROP_LOG_INTERVAL_NANOS) {
            lastDropLog.put(player.getUniqueId(), now);
            plugin.logger(Level.WARNING, "Dropped mod channel traffic from " + player.getName() + ": " + reason + " (further drops suppressed for 60s)");
        }
    }
}
