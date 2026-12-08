package org.retromc.evolutions.bungee.packets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import net.md_5.bungee.protocol.BadPacketException;
import net.md_5.bungee.protocol.packet.AbstractPacketHandler;
import net.md_5.bungee.protocol.packet.DefinedPacket;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;
import org.retromc.evolutions.core.protocol.JsonEventPacketCodec;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;

public class Packet221JsonEvent extends DefinedPacket {

    public static final int PACKET_ID = JsonEventPacketCodec.PACKET_ID;

    private static Gson gson = new Gson();

    public String jsonString;

    public Packet221JsonEvent() {
        super(PACKET_ID);
    }

    public Packet221JsonEvent(String jsonString) {
        this();
        this.jsonString = jsonString;
    }

    public Packet221JsonEvent(JsonObject jsonObject) {
        this();
        this.jsonString = gson.toJson(jsonObject);
    }

    public Packet221JsonEvent(JsonEvent jsonEvent) {
        this();
        this.jsonString = JsonEventRegistry.encode(jsonEvent);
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
        this.jsonString = JsonEventPacketCodec.read(datainput);
    }

    private void write(DataOutput dataoutput) throws IOException {
        if (jsonString == null) {
            return;
        }

        JsonEventPacketCodec.write(dataoutput, jsonString);
    }

    // Handled by JsonPacketInterceptor, or forwarded as raw bytes by the proxy's bridges
    @Override
    public void handle(AbstractPacketHandler handler) {
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Packet221JsonEvent && Objects.equals(jsonString, ((Packet221JsonEvent) obj).jsonString);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(jsonString);
    }

    @Override
    public String toString() {
        return "Packet221JsonEvent(" + jsonString + ")";
    }
}
