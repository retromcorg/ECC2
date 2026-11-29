package org.retromc.evolutions.bukkit.packets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.server.NetHandler;
import net.minecraft.server.Packet;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Poseidon V1 variant: a net.minecraft.server packet registered with {@code Packet.registerPacket}.
 * The wire format is the same as the V2 variant.
 */
public class Packet221JsonEvent extends Packet {

    public static final int PACKET_ID = 221;

    private static final int MAX_PACKET_SIZE = 256000; // 500 KB

    private static Gson gson = new Gson();

    public String jsonString;

    // Used by the server to instantiate incoming packets
    public Packet221JsonEvent() {
    }

    public Packet221JsonEvent(String jsonString) {
        this.jsonString = jsonString;
    }

    public Packet221JsonEvent(JsonObject jsonObject) {
        this.jsonString = gson.toJson(jsonObject);
    }

    public Packet221JsonEvent(JsonEvent jsonEvent) {
        this.jsonString = JsonEventRegistry.encode(jsonEvent);
    }

    @Override
    public void a(DataInputStream datainputstream) throws IOException {
        int length = datainputstream.readInt();
        if (length < 0 || length > MAX_PACKET_SIZE) {
            throw new IOException("Invalid JSON data length: " + length + ", min: 0, max: " + MAX_PACKET_SIZE);
        }
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(datainputstream.readChar());
        }
        this.jsonString = sb.toString();
    }

    @Override
    public void a(DataOutputStream dataoutputstream) throws IOException {
        if (jsonString == null) {
            return;
        }

        if (jsonString.length() > MAX_PACKET_SIZE) {
            throw new IOException("JSON data exceeds maximum allowed size");
        }

        dataoutputstream.writeInt(jsonString.length());
        dataoutputstream.writeChars(jsonString);
    }

    // Handled through PlayerReceivePacketEvent in PlatformListener, not the NetHandler
    @Override
    public void a(NetHandler nethandler) {
    }

    @Override
    public int a() {
        return jsonString == null ? 0 : 4 + jsonString.length() * 2;
    }
}
