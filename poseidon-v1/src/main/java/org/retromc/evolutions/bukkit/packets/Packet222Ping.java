package org.retromc.evolutions.bukkit.packets;

import net.minecraft.server.NetHandler;
import net.minecraft.server.Packet;
import org.retromc.evolutions.core.protocol.PingPacketCodec;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Poseidon V1 variant: a net.minecraft.server packet registered with {@code Packet.registerPacket}.
 * The wire format is the same as the V2 variant.
 */
public class Packet222Ping extends Packet {

    public static final int PACKET_ID = PingPacketCodec.PACKET_ID;

    public long time; // Use System.nanoTime() serverside to prevent NTP and stuff from interfering with the ping times

    // Used by the server to instantiate incoming packets
    public Packet222Ping() {
    }

    public Packet222Ping(long time) {
        this.time = time;
    }

    @Override
    public void a(DataInputStream datainputstream) throws IOException {
        this.time = PingPacketCodec.read(datainputstream);
    }

    @Override
    public void a(DataOutputStream dataoutputstream) throws IOException {
        PingPacketCodec.write(dataoutputstream, time);
    }

    // Handled through PlayerReceivePacketEvent in PlatformListener, not the NetHandler
    @Override
    public void a(NetHandler nethandler) {
    }

    @Override
    public int a() {
        return PingPacketCodec.SIZE;
    }
}
