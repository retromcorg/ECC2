package org.retromc.evolutions.bukkit.listeners;

import com.legacyminecraft.poseidon.event.network.ServerReceivePacketEvent;
import com.legacyminecraft.poseidon.network.connection.PlayerConnection;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.retromc.retrobridge.RetroBridge;
import org.retromc.evolutions.bukkit.Config;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.events.ClientHandshakeEvent;
import org.retromc.evolutions.bukkit.events.EventTasks;
import org.retromc.evolutions.bukkit.models.ClientStatus;
import org.retromc.evolutions.bukkit.packets.Packet221JsonEvent;
import org.retromc.evolutions.bukkit.packets.Packet222Ping;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;
import org.retromc.evolutions.core.events.v1.*;
import org.retromc.evolutions.core.privileges.ClientPrivilege;
import org.retromc.evolutions.core.privileges.ClientPrivilegeManager;
import org.retromc.evolutions.core.utils.SemVer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

import static org.retromc.evolutions.bukkit.Utility.hasPermission;

public class ECCListener implements org.bukkit.event.Listener {
    private final EvolutionClientControl plugin;
    private final Config config;
    private final EventTasks eventTasks;

    private static final long TYPING_TIMEOUT_TICKS = 100L;

    private final Set<UUID> typingPlayers = new HashSet<UUID>();
    private final Map<UUID, Integer> typingTimeoutTasks = new HashMap<UUID, Integer>();

    // Constructor to link the plugin instance
    public ECCListener(EvolutionClientControl plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
        this.eventTasks = plugin.getEventTasks();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(final PlayerJoinEvent event) {
        plugin.debugLogger(Level.INFO, "Player " + event.getPlayer().getName() + " has joined the server. Initializing client status.");
        plugin.setClientStatus(event.getPlayer().getUniqueId(), new ClientStatus());

        plugin.getNametagManager().clearIfInvalid(event.getPlayer());

        // Send the new player list to all connected clients
        PlayerListEvent playerListEvent = eventTasks.generatePlayerListEvent();
        eventTasks.sendJsonEventToAllEvoClients(playerListEvent);

        Player player = event.getPlayer();
        PlayerConnection connection = player.getConnection();
        if (connection == null) {
            plugin.debugLogger(Level.INFO, "No connection available for " + player.getName() + "; skipping client detection.");
            return;
        }
        // Poseidon owns the top bit of the login flags byte (plugin messaging support), so mask it off
        int connectionType = connection.getConnectionFlags() & 0x7F;

        if (connectionType == 40) {
            if (plugin.getConfig().getConfigBoolean("settings.block-beta-evolutions-1.value")) {
                plugin.logger(Level.INFO, "Blocking " + player.getName() + " from connecting due to using Beta Evolutions V1 client.");
                player.kickPlayer(ChatColor.RED + "Update BetaEVO at evolutions.retromc.org");
                event.setJoinMessage(null); // Clear the join message since they won't actually be joining to prevent spam in chat.
                return;
            }

            plugin.logger(Level.INFO, player.getName() + " has connected with Beta Evolutions V1 client (Unsupported). Connection Type: " + connectionType);
            return;
        } else if (connectionType != 41) {
            plugin.logger(Level.INFO, player.getName() + " has connected with a non-Evolutions Client Control compatible client. Connection Type: " + connectionType);
            return;
        }

        plugin.logger(Level.INFO, player.getName() + " has connected with an Evolutions Client Control compatible client. Connection Type: " + connectionType);

        // Send a Beta Evolutions Handshake
        String serverName = this.config.getConfigString("settings.server-info.name.value");

        // Null when unset or blank, which leaves the client on its own tab list defaults
        String tablistTopText = this.config.getConfigColouredString("settings.server-info.tablist-top-text.value");
        String tablistBottomText = this.config.getConfigColouredString("settings.server-info.tablist-bottom-text.value");

        // Null when unset or blank, which leaves the client on its default skin/cape server
        String skinServerUrl = this.config.getConfigOptionalString("settings.server-info.skin-server-url.value");
        String capeServerUrl = this.config.getConfigOptionalString("settings.server-info.cape-server-url.value");

        HandshakeInitiationEvent handshakeInitiationEvent = new HandshakeInitiationEvent(serverName, this.plugin.getDescription().getVersion(), tablistTopText, tablistBottomText, skinServerUrl, capeServerUrl);
        handshakeInitiationEvent.playerUuid = player.getUniqueId();
        eventTasks.sendPacket(player, handshakeInitiationEvent, true);
    }

    @EventHandler
    public void onPlayerQuit(final org.bukkit.event.player.PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        plugin.removeClientStatus(uuid); // Remove any handshake state for the player
        plugin.getPingTracker().clear(uuid);
        plugin.getModChannelRelay().onSessionEnd(event.getPlayer());
        plugin.getCookieService().onSessionEnd(event.getPlayer());

        cancelTypingTimeout(uuid);
        boolean wasTyping = typingPlayers.remove(uuid);

        // Send the updated player list to all connected clients one tick later to ensure the player has fully disconnected
        plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, () -> {
            PlayerListEvent playerListEvent = eventTasks.generatePlayerListEvent();
            eventTasks.sendJsonEventToAllEvoClients(playerListEvent);

            if (wasTyping) {
                broadcastTypingList();
            }
        }, 1L);
    }

    public void onJsonEvent(JsonEvent event, Player player) {
        // Incoming JSON events from players can be handled here

        if (event instanceof HandshakeResponseEvent) {
            HandshakeResponseEvent responseEvent = (HandshakeResponseEvent) event;
            plugin.logger(Level.INFO, "Received handshake response from " + player.getName() + ": Client Version " + responseEvent.betaEvolutionsVersion + ", Client Java Version " + responseEvent.javaVersion);

            ClientStatus status = new ClientStatus(responseEvent.accepted, responseEvent.betaEvolutionsVersion, responseEvent.javaVersion);

            if (!responseEvent.accepted) {
                plugin.logger(Level.INFO, "Player " + player.getName() + " does not support Evolutions Client Control protocol. No further communication will occur.");
                return;
            }

            boolean isSnapshot = false; // Is version -Unstable.
            String clientVersion = responseEvent.betaEvolutionsVersion;

            if(responseEvent.betaEvolutionsVersion != null && responseEvent.betaEvolutionsVersion.toLowerCase().contains("-snapshot")) {
                isSnapshot = true;
                // Split on - and take the first part to remove the -snapshot suffix and git hash if present
                clientVersion = responseEvent.betaEvolutionsVersion.toLowerCase().split("-")[0];
            }

            // Legacy versions used -Unstable
            if (responseEvent.betaEvolutionsVersion != null && responseEvent.betaEvolutionsVersion.toLowerCase().contains("-unstable")) {
                isSnapshot = true;
                clientVersion = responseEvent.betaEvolutionsVersion.toLowerCase().replace("-unstable", "");
            }

            // Check the client meets the minimum version requirement
            String minimumVersion = config.getString("settings.server-info.minimum-client-version.value", "2.0.0");

            SemVer.Result versionCheck = SemVer.compare(clientVersion, minimumVersion);

            if (versionCheck == SemVer.Result.OLDER) {
                plugin.logger(Level.INFO, "Player " + player.getName() + " is using an outdated client version (" + responseEvent.betaEvolutionsVersion + "). Minimum required version is " + minimumVersion + ". No further communication will occur.");

                DisconnectEvent disconnectEvent = new DisconnectEvent("Outdated client version. Minimum required version is " + minimumVersion + ".");
                eventTasks.sendPacket(player, disconnectEvent, true);
                plugin.setClientStatus(player.getUniqueId(), new ClientStatus()); // Set to non-Evolutions client to prevent further communication
                return;
            }


            if (versionCheck == SemVer.Result.UNKNOWN) {
                plugin.logger(Level.INFO, "Player " + player.getName() + " is using an unknown client version (" + responseEvent.betaEvolutionsVersion + "). Allowing connection.");
            }


            plugin.setClientStatus(player.getUniqueId(), status); // Save the client's handshake after checks

            // Send another PlayerListEvent to all players to sync the new player and update others that it is a BetaEVO client
            PlayerListEvent playerListEvent = eventTasks.generatePlayerListEvent();
            eventTasks.sendJsonEventToAllEvoClients(playerListEvent);

            // Send the privileges to the user
            ClientPrivilegeManager privilegeManager = new ClientPrivilegeManager();

            for (ClientPrivilege privilege : ClientPrivilege.values()) {
                boolean hasPermission = player.hasPermission(privilege.getPermissionNode()) || player.isOp() || player.hasPermission("evolutions.client.admin");

                // Don't offer the painting selector when this server can't change paintings
                if (privilege == ClientPrivilege.PAINTING_SELECTOR && !plugin.getPaintingSelector().isAvailable()) {
                    hasPermission = false;
                }

                privilegeManager.set(privilege, hasPermission);
            }

            ClientPrivilegesEvent privilegesEvent = privilegeManager.toEvent();
            eventTasks.sendPacket(player, privilegesEvent);

            if (plugin.getIntegrationManager() != null) {
                VanishStateEvent vanishStateEvent = new VanishStateEvent(plugin.getIntegrationManager().isVanished(player.getUniqueId()));
                eventTasks.sendPacket(player, vanishStateEvent);
            }

            // Offer the mod channel relay (version gated, older clients never see it)
            plugin.getModChannelRelay().onClientReady(player);

            Bukkit.getPluginManager().callEvent(new ClientHandshakeEvent(player, status));
        } else if (event instanceof PlayerListEvent) {
            // Handle PlayerList request from client
            plugin.logger(Level.INFO, "Player list requested by " + player.getName());

            PlayerListEvent response = eventTasks.generatePlayerListEvent();

            eventTasks.sendPacket(player, response);

            plugin.logger(Level.INFO, "Sent player list with " + response.players.size() + " players to " + player.getName());

        } else if (event instanceof DisconnectEvent) {
            DisconnectEvent disconnectEvent = (DisconnectEvent) event;
            plugin.logger(Level.INFO, "Received disconnect event from " + player.getName() + ": Reason - " + disconnectEvent.reason);

            // Set the player to a non-Evolutions client. This should stop any further communication.
            plugin.setClientStatus(player.getUniqueId(), new ClientStatus());
            plugin.getModChannelRelay().onSessionEnd(player);
            plugin.getCookieService().onSessionEnd(player);
        } else if (event instanceof StaffTeleportEvent) {
            StaffTeleportEvent staffTeleportEvent = (StaffTeleportEvent) event;

            if (!(player.hasPermission(ClientPrivilege.STAFF_TELEPORT.getPermissionNode()) || player.isOp() || player.hasPermission("evolutions.client.admin"))) {
                plugin.logger(Level.WARNING, "Player " + player.getName() + " attempted to use StaffTeleportEvent without permission.");
                return;
            }

            Location location = new Location(player.getWorld(), staffTeleportEvent.x, staffTeleportEvent.y, staffTeleportEvent.z, staffTeleportEvent.yaw, staffTeleportEvent.pitch);
            player.teleport(location);
            eventTasks.sendPacket(player, staffTeleportEvent);
        } else if (event instanceof VanishStateEvent) {
            VanishStateEvent vanishStateEvent = (VanishStateEvent) event;

            if (!(player.hasPermission(ClientPrivilege.VANISH.getPermissionNode()) || player.isOp() || player.hasPermission("evolutions.client.admin"))) {
                plugin.logger(Level.WARNING, "Player " + player.getName() + " attempted to change vanish state without permission.");
                return;
            }

            if (plugin.getIntegrationManager() == null) {
                plugin.logger(Level.WARNING, "VanishStateEvent received but integration manager is not available. Unable to process vanish state change.");
                return;
            }

            boolean requestedState = vanishStateEvent.state;
            boolean currentVanishState = plugin.getIntegrationManager().isVanished(player.getUniqueId());
            if (currentVanishState != requestedState) {
                plugin.logger(Level.INFO, player.getName() + " changing vanish state to " + requestedState);
                if (!plugin.getIntegrationManager().setVanished(player.getUniqueId(), requestedState)) {
                    plugin.logger(Level.WARNING, "Failed to change vanish state for " + player.getName() + " using the configured integration.");
                } else {
                    PlayerListEvent playerListEvent = eventTasks.generatePlayerListEvent();
                    eventTasks.sendJsonEventToAllEvoClients(playerListEvent);
                }
            }

            eventTasks.sendPacket(player, new VanishStateEvent(plugin.getIntegrationManager().isVanished(player.getUniqueId())));
        } else if (event instanceof PlayerTypingEvent) {
            PlayerTypingEvent typingEvent = (PlayerTypingEvent) event;
            if (typingEvent.typing == null) return;

            UUID uuid = player.getUniqueId();
            cancelTypingTimeout(uuid);

            boolean changed;
            if (typingEvent.typing) {
                changed = typingPlayers.add(uuid);
                int taskId = plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, () -> {
                    if (typingPlayers.remove(uuid)) {
                        broadcastTypingList();
                    }
                    typingTimeoutTasks.remove(uuid);
                }, TYPING_TIMEOUT_TICKS);
                typingTimeoutTasks.put(uuid, taskId);
            } else {
                changed = typingPlayers.remove(uuid);
            }

            if (changed) {
                broadcastTypingList();
            }
        } else if (event instanceof QuickPlayerTeleportEvent) {
            QuickPlayerTeleportEvent quickPlayerTeleportEvent = (QuickPlayerTeleportEvent) event;

            if (!(player.hasPermission(ClientPrivilege.QUICK_PLAYER_TELEPORT.getPermissionNode()) || player.isOp() || player.hasPermission("evolutions.client.admin"))) {
                plugin.logger(Level.WARNING, "Player " + player.getName() + " attempted to use QuickPlayerTeleportEvent without permission.");
                return;
            }

            String targetPlayerName = quickPlayerTeleportEvent.username;
            if (targetPlayerName == null || targetPlayerName.isEmpty()) {
                plugin.logger(Level.WARNING, "QuickPlayerTeleportEvent received with empty target username from " + player.getName());
                return;
            }

            Player targetPlayer = plugin.getServer().getPlayerExact(targetPlayerName);
            if (targetPlayer == null || !targetPlayer.isOnline()) {
                QuickPlayerTeleportEvent responseEvent = new QuickPlayerTeleportEvent(targetPlayerName, false);
                eventTasks.sendPacket(player, responseEvent);
                plugin.logger(Level.WARNING, "QuickPlayerTeleportEvent: Target player '" + targetPlayerName + "' not found or offline for " + player.getName());
                return;
            }

            quickPlayerTeleportEvent.success = player.teleport(targetPlayer.getLocation());
            eventTasks.sendPacket(player, quickPlayerTeleportEvent);
        } else if (event instanceof PaintingSelectEvent) {
            plugin.getPaintingSelector().handleSelectEvent(player, (PaintingSelectEvent) event);
        } else if (event instanceof ModChannelRegisterEvent) {
            plugin.getModChannelRelay().handleRegister(player, (ModChannelRegisterEvent) event);
        } else if (event instanceof ModMessageEvent) {
            plugin.getModChannelRelay().handleMessage(player, (ModMessageEvent) event);
        } else if (event instanceof CookieResponseEvent) {
            plugin.getCookieService().handleResponse(player, (CookieResponseEvent) event);
        }
    }

    private void cancelTypingTimeout(UUID uuid) {
        Integer taskId = typingTimeoutTasks.remove(uuid);
        if (taskId != null) {
            plugin.getServer().getScheduler().cancelTask(taskId);
        }
    }

    private void broadcastTypingList() {
        List<PlayerTypingEvent.TypingPlayer> list = new ArrayList<>();
        for (UUID uuid : typingPlayers) {
            Player p = plugin.getServer().getPlayer(uuid);
            if (p != null && p.isOnline()) {
                list.add(new PlayerTypingEvent.TypingPlayer(p.getName(), uuid.toString()));
            }
        }
        eventTasks.sendJsonEventToAllEvoClients(new PlayerTypingEvent(list), "2.0.5", true);
    }

    // Fired on the Netty decoder thread, so only thread safe work may happen here directly.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerReceivePacket(ServerReceivePacketEvent event) {
        if (event.getPacket() instanceof Packet222Ping) {
            Player player = event.getPlayer();
            if (player != null) {
                plugin.getPingTracker().handlePingResponse(player, (Packet222Ping) event.getPacket());
            }
            return;
        }

        // Only process Packet221JsonEvent packets from here
        if (!(event.getPacket() instanceof Packet221JsonEvent)) {
            return;
        }

        Packet221JsonEvent jsonPacket = (Packet221JsonEvent) event.getPacket();

        // Decoding is safe off the main thread and keeps large payloads off the server tick
        final JsonEvent jsonEvent = JsonEventRegistry.decode(jsonPacket.jsonString);

        final Player player = event.getPlayer();

        if (jsonEvent == null) {
            plugin.logger(Level.WARNING, "Received unknown or malformed JSON event from player " + (player == null ? "unknown" : player.getName()));
            return;
        }

        if (player == null) {
            plugin.logger(Level.WARNING, "Received JSON event for a connection with no player attached");
            return;
        }

        // Hand off to the main thread; onJsonEvent touches the Bukkit API
        Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> onJsonEvent(jsonEvent, player));
    }

    @EventHandler
    public void onPluginEnableEvent(PluginEnableEvent event) {
        if (event.getPlugin().getDescription().getName().equalsIgnoreCase("RetroBridge")) {
            plugin.logger(Level.INFO, "RetroBridge has been enabled. Core integrations will use bridge providers where available.");
            this.plugin.setRetroBridge((RetroBridge) event.getPlugin());
        }
    }

    @EventHandler
    public void onPluginDisableEvent(PluginDisableEvent event) {
        if (event.getPlugin().getDescription().getName().equalsIgnoreCase("RetroBridge")) {
            plugin.logger(Level.WARNING, "RetroBridge has been disabled. Core will fall back to direct plugin integrations where possible.");
            this.plugin.setRetroBridge(null);
        }
    }

    @EventHandler
    public void onPlayerCommandPreprocessEvent(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage().toLowerCase();

        if (message.startsWith("/vanish") || message.startsWith("/unvanish") ||message.startsWith("/fakequit") || message.startsWith("/fq") || message.startsWith("/fj") || message.startsWith("/fakejoin")) {
            plugin.getServer().getScheduler().scheduleSyncDelayedTask(plugin, new Runnable() {
                public void run() {
                    Player player = event.getPlayer();
                    if (plugin.getIntegrationManager() != null) {
                        VanishStateEvent vanishStateEvent = new VanishStateEvent(plugin.getIntegrationManager().isVanished(player.getUniqueId()));
                        eventTasks.sendPacket(player, vanishStateEvent);

                        PlayerListEvent playerListEvent = eventTasks.generatePlayerListEvent();
                        eventTasks.sendJsonEventToAllEvoClients(playerListEvent);
                    }
                }
            }, 5L);
        }
    }
}
