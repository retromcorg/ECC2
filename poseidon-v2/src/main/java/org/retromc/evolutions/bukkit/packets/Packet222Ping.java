package org.retromc.evolutions.bukkit.packets;

import com.legacyminecraft.poseidon.network.protocol.DuplexPacket;
import com.legacyminecraft.poseidon.network.protocol.codec.PacketCodec;
import org.retromc.evolutions.core.protocol.PingPacketCodec;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

public class Packet222Ping implements DuplexPacket {

    public static final int PACKET_ID = PingPacketCodec.PACKET_ID;

    public static final PacketCodec<Packet222Ping> CODEC =
            PacketCodec.of(Packet222Ping::write, Packet222Ping::new);

    public long time; // Use System.nanoTime() serverside to prevent NTP and stuff from interfering with the ping times

    public Packet222Ping() {
    }

    public Packet222Ping(long time) {
        this.time = time;
    }

    private Packet222Ping(DataInput datainput) throws IOException {
        this.time = PingPacketCodec.read(datainput);
    }

    private void write(DataOutput dataoutput) throws IOException {
        PingPacketCodec.write(dataoutput, time);
    }
}
