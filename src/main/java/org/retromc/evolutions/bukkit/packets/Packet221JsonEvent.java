package org.retromc.evolutions.bukkit.packets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.legacyminecraft.poseidon.network.protocol.DuplexPacket;
import com.legacyminecraft.poseidon.network.protocol.codec.PacketCodec;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

public class Packet221JsonEvent implements DuplexPacket {

    public static final int PACKET_ID = 221;

    public static final PacketCodec<Packet221JsonEvent> CODEC =
            PacketCodec.of(Packet221JsonEvent::write, Packet221JsonEvent::new);

    private static final int MAX_PACKET_SIZE = 256000; // 500 KB

    private static Gson gson = new Gson();

    public String jsonString;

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

    private Packet221JsonEvent(DataInput datainput) throws IOException {
        int length = datainput.readInt();
        if (length < 0 || length > MAX_PACKET_SIZE) {
            throw new IOException("Invalid JSON data length: " + length + ", min: 0, max: " + MAX_PACKET_SIZE);
        }
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(datainput.readChar());
        }
        this.jsonString = sb.toString();
    }

    private void write(DataOutput dataoutput) throws IOException {
        if (jsonString == null) {
            return;
        }

        if (jsonString.length() > MAX_PACKET_SIZE) {
            throw new IOException("JSON data exceeds maximum allowed size");
        }

        dataoutput.writeInt(jsonString.length());
        dataoutput.writeChars(jsonString);
    }
}
