package org.retromc.evolutions.bukkit.packets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.server.NetHandler;
import net.minecraft.server.Packet;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;
import org.retromc.evolutions.core.protocol.JsonEventPacketCodec;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Poseidon V1 variant: a net.minecraft.server packet registered with {@code Packet.registerPacket}.
 * The wire format is the same as the V2 variant.
 */
public class Packet221JsonEvent extends Packet {

    public static final int PACKET_ID = JsonEventPacketCodec.PACKET_ID;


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
        this.jsonString = JsonEventPacketCodec.read(datainputstream);
    }

    @Override
    public void a(DataOutputStream dataoutputstream) throws IOException {
        if (jsonString == null) {
            return;
        }

        JsonEventPacketCodec.write(dataoutputstream, jsonString);
    }

    // Handled through PlayerReceivePacketEvent in PlatformListener, not the NetHandler
    @Override
    public void a(NetHandler nethandler) {
    }

    @Override
    public int a() {
        return JsonEventPacketCodec.size(jsonString);
    }
}
