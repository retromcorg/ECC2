package org.retromc.evolutions.bukkit.voip;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.Config;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.commands.VoipCommands;
import org.retromc.evolutions.bukkit.commands.VoipPartyCommands;
import org.retromc.evolutions.core.events.v1.VoipOfferEvent;
import org.retromc.evolutions.core.privileges.ClientPrivilege;

import java.net.SocketException;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Proximity voice chat for Beta Evolutions clients: the UDP relay, the offer that tells a client where the
 * relay is, voice mutes and VOIP parties.
 * <p>
 * Does nothing until {@link #start()} has succeeded, so every entry point is safe to call when VOIP is off.
 */
public class VoipService {
    // Bumped when the relay protocol changes in a way older clients cannot follow
    private static final int COMPATIBILITY_VERSION = 1;

    private static final int TOKEN_LENGTH = 8;
    private static final String TOKEN_CHARSET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    // Player positions are refreshed this often. Voice range is 128 blocks, so half a second is plenty.
    private static final long STATE_UPDATE_TICKS = 10L;
    private static final long CLEANUP_TICKS = 1200L;

    private final EvolutionClientControl plugin;
    private final SecureRandom random = new SecureRandom();

    private boolean running = false;

    private String address;
    private int port;

    private VoipStateTracker stateTracker;
    private VoipMuteManager muteManager;
    private VoipPartyManager partyManager;
    private VoipPartyCommands partyCommands;
    private VoipRelayServer relayServer;

    public VoipService(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    /**
     * Binds the relay port and registers the tasks and commands.
     *
     * @return false if the relay could not be started, in which case VOIP stays off
     */
    public boolean start() {
        Config config = plugin.getConfig();
        address = config.getConfigString("settings.voip.address.value");
        port = config.getConfigInteger("settings.voip.port.value");

        stateTracker = new VoipStateTracker();
        partyManager = new VoipPartyManager();
        relayServer = new VoipRelayServer(plugin, port, stateTracker, partyManager);

        try {
            relayServer.open();
        } catch (SocketException e) {
            plugin.logger(Level.SEVERE, "Failed to start the VOIP relay on UDP port " + port + ": " + e.getMessage() + ". VOIP is disabled.");
            return false;
        }
        relayServer.start();

        muteManager = new VoipMuteManager(plugin);
        partyCommands = new VoipPartyCommands(plugin, partyManager);

        plugin.getServer().getScheduler().scheduleSyncRepeatingTask(plugin, this::updateStates, STATE_UPDATE_TICKS, STATE_UPDATE_TICKS);
        plugin.getServer().getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            partyManager.cleanupExpiredInvites();
            muteManager.cleanupExpired();
        }, CLEANUP_TICKS, CLEANUP_TICKS);

        plugin.getCommand("relay").setExecutor(new VoipCommands(plugin, relayServer, muteManager));
        plugin.getCommand("vparty").setExecutor(partyCommands);

        running = true;
        plugin.logger(Level.INFO, "VOIP relay started on UDP port " + port + ". Clients are told to connect to " + address + ":" + port + ".");
        return true;
    }

    public void shutdown() {
        if (!running) {
            return;
        }
        running = false;
        relayServer.shutdown();
    }

    public boolean isRunning() {
        return running;
    }

    // Copies what the relay thread needs off the Bukkit API and forgets everyone who has left
    private void updateStates() {
        Player[] players = plugin.getServer().getOnlinePlayers();
        Set<UUID> online = new HashSet<>(players.length * 2);

        for (Player player : players) {
            online.add(player.getUniqueId());
            stateTracker.track(player).setCanTalk(!muteManager.isMuted(player.getName()));
        }

        stateTracker.retainAll(online);
    }

    /**
     * Called once a Beta Evolutions client has completed its handshake. Tells the client where the relay is,
     * if the player is allowed to use voice chat.
     */
    public void onClientReady(Player player) {
        if (!running) {
            return;
        }

        if (!(player.hasPermission(ClientPrivilege.VOIP_CONNECT.getPermissionNode()) || player.isOp() || player.hasPermission("evolutions.client.admin"))) {
            plugin.debugLogger(Level.INFO, "Not sending a VOIP offer to " + player.getName() + ": no permission.");
            return;
        }

        String authToken = generateToken();

        VoipStateTracker.VoipPlayerState state = stateTracker.track(player);
        state.setCanTalk(!muteManager.isMuted(player.getName()));
        state.setAuthenticationToken(authToken);

        VoipOfferEvent offer = new VoipOfferEvent(player.getUniqueId(), authToken, address, port, COMPATIBILITY_VERSION);
        if (plugin.getEventTasks().sendPacket(player, offer)) {
            plugin.debugLogger(Level.INFO, "VOIP offer sent to " + player.getName());
        } else {
            plugin.logger(Level.WARNING, "Failed to send VOIP offer to " + player.getName());
        }
    }

    /** Called when a player quits. */
    public void onSessionEnd(Player player) {
        if (!running) {
            return;
        }

        UUID uuid = player.getUniqueId();
        stateTracker.remove(uuid);

        if (!partyManager.isInParty(uuid)) {
            return;
        }

        Set<UUID> affected = partyManager.leave(uuid);
        if (affected == null) {
            return;
        }
        affected.remove(uuid);

        // Send the remaining members their new party, which is empty if the party was disbanded
        partyCommands.sendPartyUpdate(affected);
        for (UUID memberUUID : affected) {
            Player member = plugin.getServer().getPlayer(memberUUID);
            if (member != null) {
                member.sendMessage(ChatColor.YELLOW + "[VParty] " + player.getName() + " left the party (disconnected).");
            }
        }
    }

    /** Applies a mute or unmute to a player who is online now. The periodic update covers everyone else. */
    public void setCanTalk(Player player, boolean canTalk) {
        VoipStateTracker.VoipPlayerState state = stateTracker.get(player.getUniqueId());
        if (state != null) {
            state.setCanTalk(canTalk);
        }
    }

    // The code a client must put in every packet it sends to the relay
    private String generateToken() {
        char[] token = new char[TOKEN_LENGTH];
        for (int i = 0; i < token.length; i++) {
            token[i] = TOKEN_CHARSET.charAt(random.nextInt(TOKEN_CHARSET.length()));
        }
        return new String(token);
    }
}
