package org.retromc.evolutions.bukkit.packets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.legacyminecraft.poseidon.network.protocol.DuplexPacket;
import com.legacyminecraft.poseidon.network.protocol.codec.PacketCodec;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;
import org.retromc.evolutions.core.protocol.JsonEventPacketCodec;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

public class Packet221JsonEvent implements DuplexPacket {

    public static final int PACKET_ID = JsonEventPacketCodec.PACKET_ID;

    public static final PacketCodec<Packet221JsonEvent> CODEC =
            PacketCodec.of(Packet221JsonEvent::write, Packet221JsonEvent::new);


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
        this.jsonString = JsonEventPacketCodec.read(datainput);
    }

    private void write(DataOutput dataoutput) throws IOException {
        if (jsonString == null) {
            return;
        }

        JsonEventPacketCodec.write(dataoutput, jsonString);
    }
}
