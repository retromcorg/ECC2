package org.retromc.evolutions.bukkit.voip;

import org.retromc.evolutions.bukkit.Config;
import org.retromc.evolutions.bukkit.EvolutionClientControl;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * UDP relay for proximity voice chat. Clients send Opus frames here and the relay forwards them to the other
 * clients in range. The audio is never decoded.
 * <p>
 * Packet from a client: type(1) + uuid(16) + codeLength(2) + code + x(8) + y(8) + z(8) [+ opus data].
 * Packet to a client: type(1) + sender uuid(16) + x(8) + y(8) + z(8) + opus data.
 * <p>
 * Everything in here runs on the relay thread, so it only reads {@link VoipStateTracker} and
 * {@link VoipPartyManager}, never the Bukkit API.
 */
public class VoipRelayServer extends Thread {
    private static final byte PACKET_TYPE_HEARTBEAT = 0;
    private static final byte PACKET_TYPE_VOICE = 1;

    // type + uuid + code length
    private static final int CLIENT_HEADER_SIZE = 1 + 16 + 2;
    private static final int POSITION_SIZE = 24;

    // How far a client may claim to be from where the server has them
    private static final double MAX_DESYNC_DISTANCE = 64.0;
    private static final double MAX_DESYNC_DISTANCE_SQ = MAX_DESYNC_DISTANCE * MAX_DESYNC_DISTANCE;

    // How far voice carries, in blocks
    private static final double MAX_DISTANCE = 128.0;
    private static final double MAX_DISTANCE_SQUARED = MAX_DISTANCE * MAX_DISTANCE;

    private static final long CLEANUP_INTERVAL_MS = 10000L;

    private final EvolutionClientControl plugin;
    private final VoipStateTracker stateTracker;
    private final VoipPartyManager partyManager;
    private final int port;

    private DatagramSocket socket;
    private volatile boolean running = true;

    // Keyed by "address:port"
    private final Map<String, ClientInfo> clients = new ConcurrentHashMap<String, ClientInfo>();

    // Statistics. Only the relay thread writes them.
    private volatile long packetsReceived = 0;
    private volatile long packetsRelayed = 0;
    private volatile long heartbeatsReceived = 0;
    private volatile long voicePacketsReceived = 0;

    // Config
    private final long clientTimeout;
    private final int maxClients;
    private final int bufferSize;
    private final boolean enableLogging;
    private final boolean enableVerboseLogging;

    public VoipRelayServer(EvolutionClientControl plugin, int port, VoipStateTracker stateTracker, VoipPartyManager partyManager) {
        super("ECC-VOIP-Relay");
        this.plugin = plugin;
        this.port = port;
        this.stateTracker = stateTracker;
        this.partyManager = partyManager;
        this.setDaemon(true);

        Config config = plugin.getConfig();
        clientTimeout = config.getConfigLong("settings.voip.client-timeout.value");
        maxClients = config.getConfigInteger("settings.voip.max-clients.value");
        enableLogging = config.getConfigBoolean("settings.voip.logging.value");
        enableVerboseLogging = config.getConfigBoolean("settings.voip.verbose-logging.value");

        int configuredBufferSize = config.getConfigInteger("settings.voip.buffer-size.value");
        if (configuredBufferSize < 4096) {
            plugin.logger(Level.WARNING, "VOIP buffer size too small (" + configuredBufferSize + "), increasing to 4096");
            configuredBufferSize = 4096;
        }
        bufferSize = configuredBufferSize;
    }

    /**
     * Binds the UDP port. Call before {@link #start()}.
     *
     * @throws SocketException if the port cannot be bound
     */
    public void open() throws SocketException {
        socket = new DatagramSocket(port);
        socket.setSoTimeout(100);
    }

    @Override
    public void run() {
        byte[] buffer = new byte[bufferSize];
        long nextCleanup = System.currentTimeMillis() + CLEANUP_INTERVAL_MS;

        try {
            while (running) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);
                    packetsReceived++;
                    handlePacket(packet);
                } catch (SocketTimeoutException e) {
                    // Nothing arrived, fall through to the cleanup check
                } catch (IOException e) {
                    if (running) {
                        plugin.logger(Level.SEVERE, "VOIP relay error: " + e.getMessage());
                    }
                }

                long now = System.currentTimeMillis();
                if (now >= nextCleanup) {
                    nextCleanup = now + CLEANUP_INTERVAL_MS;
                    cleanupInactiveClients(now);
                }
            }
        } finally {
            socket.close();
        }
    }

    private void handlePacket(DatagramPacket packet) {
        String clientKey = packet.getAddress().getHostAddress() + ":" + packet.getPort();

        if (packet.getLength() < CLIENT_HEADER_SIZE + POSITION_SIZE) {
            verbose(Level.WARNING, "Invalid packet size from " + clientKey + ": " + packet.getLength());
            return;
        }

        ByteBuffer bb = ByteBuffer.wrap(packet.getData(), 0, packet.getLength());
        byte packetType = bb.get();
        UUID clientUUID = new UUID(bb.getLong(), bb.getLong());

        // Authentication code
        int codeLength = bb.getShort() & 0xFFFF;
        if (codeLength > bb.remaining() - POSITION_SIZE) {
            verbose(Level.WARNING, "Invalid auth code length from " + clientKey + ": " + codeLength);
            return;
        }
        byte[] codeBytes = new byte[codeLength];
        bb.get(codeBytes);

        // Only players who are online and have been sent an offer have a state with a token
        VoipStateTracker.VoipPlayerState playerState = stateTracker.get(clientUUID);
        String expectedToken = playerState == null ? null : playerState.getAuthenticationToken();
        if (expectedToken == null || !MessageDigest.isEqual(expectedToken.getBytes(StandardCharsets.UTF_8), codeBytes)) {
            verbose(Level.WARNING, clientKey + " provided an invalid auth code for " + clientUUID);
            return;
        }

        // Position (3 doubles)
        double x = bb.getDouble();
        double y = bb.getDouble();
        double z = bb.getDouble();

        double serverX = playerState.getX();
        double serverY = playerState.getY();
        double serverZ = playerState.getZ();

        // Make sure position is not wildly different from server position
        if (isWildlyDifferent(x, y, z, serverX, serverY, serverZ)) {
            if (enableVerboseLogging) {
                verbose(Level.WARNING, clientUUID + " position is wildly different from server position. Client: "
                        + String.format("(%.1f, %.1f, %.1f), Server: (%.1f, %.1f, %.1f)", x, y, z, serverX, serverY, serverZ));
            }

            // Overwrite the players position with the server position
            x = serverX;
            y = serverY;
            z = serverZ;
        }

        // Update/add client
        ClientInfo clientInfo = clients.get(clientKey);
        if (clientInfo == null || !clientInfo.playerUUID.equals(clientUUID)) {
            // A player has one client. Drop where they sent from before, so they are not sent everything twice.
            Iterator<ClientInfo> it = clients.values().iterator();
            while (it.hasNext()) {
                if (it.next().playerUUID.equals(clientUUID)) {
                    it.remove();
                }
            }

            if (clientInfo == null && clients.size() >= maxClients) {
                verbose(Level.WARNING, "Max clients reached, rejecting " + clientKey);
                return;
            }

            clientInfo = new ClientInfo(clientUUID, packet.getAddress(), packet.getPort());
            clients.put(clientKey, clientInfo);
            if (enableLogging) {
                plugin.logger(Level.INFO, "VOIP client " + clientUUID + " has connected from " + clientKey);
            }
        }
        clientInfo.lastActivity = System.currentTimeMillis();
        clientInfo.updatePosition(x, y, z);

        // Handle based on packet type
        if (packetType == PACKET_TYPE_HEARTBEAT) {
            // Heartbeat packet - just update client info
            heartbeatsReceived++;
            if (enableVerboseLogging) {
                verbose(Level.INFO, clientUUID + " heartbeat received. Coords: " + clientInfo.getPositionString());
            }
        } else if (packetType == PACKET_TYPE_VOICE) {
            // Voice packet - relay to other clients
            voicePacketsReceived++;

            byte[] opusData = new byte[bb.remaining()];
            bb.get(opusData);
            if (enableVerboseLogging) {
                verbose(Level.INFO, clientUUID + " voice packet received. Coords: " + clientInfo.getPositionString() + ", Opus size: " + opusData.length + " bytes");
            }

            relayToOtherClients(playerState, clientInfo, opusData);
        } else {
            verbose(Level.WARNING, clientUUID + " sent unknown packet type: " + packetType);
        }
    }

    private void relayToOtherClients(VoipStateTracker.VoipPlayerState senderState, ClientInfo sender, byte[] opusData) {
        // Don't relay if sender is not allowed to talk (voice muted)
        if (!senderState.canTalk()) {
            return;
        }

        UUID senderUUID = senderState.getUuid();
        String senderWorld = senderState.getWorldName();

        ByteBuffer bb = ByteBuffer.allocate(1 + 16 + POSITION_SIZE + opusData.length);
        bb.put(PACKET_TYPE_VOICE);
        bb.putLong(senderUUID.getMostSignificantBits());
        bb.putLong(senderUUID.getLeastSignificantBits());
        bb.putDouble(sender.x);
        bb.putDouble(sender.y);
        bb.putDouble(sender.z);
        bb.put(opusData);
        byte[] relayData = bb.array();

        int relayCount = 0;

        for (ClientInfo client : clients.values()) {
            if (client == sender) {
                continue;
            }

            // Null once the receiver has logged out; their client entry times out shortly after
            VoipStateTracker.VoipPlayerState receiverState = stateTracker.get(client.playerUUID);
            if (receiverState == null || !receiverState.canReceive()) {
                continue;
            }

            // A party hears each other across any distance and across worlds
            if (!partyManager.isInSameParty(senderUUID, client.playerUUID)) {
                if (senderWorld == null || !senderWorld.equals(receiverState.getWorldName())) {
                    continue;
                }

                double distance = calculateDistanceSquared(sender, client);
                if (distance > MAX_DISTANCE_SQUARED) {
                    if (enableVerboseLogging) {
                        verbose(Level.INFO, senderUUID + " -> " + client.playerUUID + " out of range (distance: "
                                + String.format("%.1f", Math.sqrt(distance)) + " blocks)");
                    }
                    continue;
                }
            }

            try {
                socket.send(new DatagramPacket(relayData, relayData.length, client.address, client.port));
                relayCount++;
            } catch (IOException e) {
                if (enableLogging && running) {
                    plugin.logger(Level.WARNING, "Failed to relay VOIP packet to " + client.playerUUID + ": " + e.getMessage());
                }
            }
        }
        packetsRelayed += relayCount;
    }

    // Squared distance, so the relay does no square root per packet
    private static double calculateDistanceSquared(ClientInfo a, ClientInfo b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private void cleanupInactiveClients(long now) {
        Iterator<ClientInfo> it = clients.values().iterator();
        while (it.hasNext()) {
            ClientInfo clientInfo = it.next();
            if (now - clientInfo.lastActivity > clientTimeout) {
                it.remove();
                if (enableLogging) {
                    plugin.logger(Level.INFO, "VOIP client " + clientInfo.playerUUID + " has disconnected due to inactivity.");
                }
            }
        }

        if (enableVerboseLogging && (clients.size() > 0 || packetsReceived > 0)) {
            plugin.logger(Level.INFO, "VOIP relay: " + clients.size() + " active clients, " + voicePacketsReceived + " voice packets received, "
                    + heartbeatsReceived + " heartbeats received, " + packetsRelayed + " packets relayed");
        }
    }

    // Callers on the per packet path check enableVerboseLogging themselves, so the message is not built for nothing
    private void verbose(Level level, String message) {
        if (enableVerboseLogging) {
            plugin.logger(level, "[VOIP] " + message);
        }
    }

    public int getPort() {
        return port;
    }

    public int getActiveClientCount() {
        return clients.size();
    }

    public long getPacketsReceived() {
        return packetsReceived;
    }

    public long getPacketsRelayed() {
        return packetsRelayed;
    }

    public long getVoicePacketsReceived() {
        return voicePacketsReceived;
    }

    public long getHeartbeatsReceived() {
        return heartbeatsReceived;
    }

    public Set<String> getClientKeys() {
        return new HashSet<String>(clients.keySet());
    }

    public void shutdown() {
        running = false;

        // Closing the socket also ends a receive that is in progress
        if (socket != null) {
            socket.close();
        }

        plugin.logger(Level.INFO, "VOIP relay stopped. Voice packets received: " + voicePacketsReceived
                + ", heartbeats received: " + heartbeatsReceived + ", packets relayed: " + packetsRelayed);
    }

    private static boolean isWildlyDifferent(double x, double y, double z, double sx, double sy, double sz) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return true;
        }

        double dx = x - sx;
        double dy = y - sy;
        double dz = z - sz;

        return dx * dx + dy * dy + dz * dz > MAX_DESYNC_DISTANCE_SQ;
    }

    // One client socket, with the last position it reported
    private static class ClientInfo {
        final UUID playerUUID;
        final InetAddress address;
        final int port;
        long lastActivity;

        double x;
        double y;
        double z;

        ClientInfo(UUID uuid, InetAddress address, int port) {
            this.playerUUID = uuid;
            this.address = address;
            this.port = port;
        }

        void updatePosition(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        String getPositionString() {
            return String.format("(%.1f, %.1f, %.1f)", x, y, z);
        }
    }
}
