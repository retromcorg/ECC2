package org.retromc.evolutions.bungee.packets;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import net.md_5.bungee.protocol.BadPacketException;
import net.md_5.bungee.protocol.packet.AbstractPacketHandler;
import net.md_5.bungee.protocol.packet.DefinedPacket;
import org.retromc.evolutions.core.protocol.PingPacketCodec;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

public class Packet222Ping extends DefinedPacket {

    public static final int PACKET_ID = PingPacketCodec.PACKET_ID;

    public long time; // Use System.nanoTime() serverside to prevent NTP and stuff from interfering with the ping times

    public Packet222Ping() {
        super(PACKET_ID);
    }

    public Packet222Ping(long time) {
        this();
        this.time = time;
    }

    @Override
    public void read(ByteBuf buf) {
        try {
            read(new ByteBufInputStream(buf));
        } catch (IOException e) {
            throw new BadPacketException(e.getMessage());
        }
    }

    @Override
    public void write(ByteBuf buf) {
        try {
            write(new ByteBufOutputStream(buf));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void read(DataInput datainput) throws IOException {
        this.time = PingPacketCodec.read(datainput);
    }

    private void write(DataOutput dataoutput) throws IOException {
        PingPacketCodec.write(dataoutput, time);
    }

    // Forwarded as raw bytes by the proxy's bridges
    @Override
    public void handle(AbstractPacketHandler handler) {
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Packet222Ping && time == ((Packet222Ping) obj).time;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(time);
    }

    @Override
    public String toString() {
        return "Packet222Ping(" + time + ")";
    }
}
