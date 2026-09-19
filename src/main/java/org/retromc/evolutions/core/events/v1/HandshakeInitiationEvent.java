package org.retromc.evolutions.core.events.v1;

import com.google.gson.JsonObject;
import org.retromc.evolutions.core.events.JsonEvent;

// This event is sent by the server to initiate a handshake with the client after confirming a Beta Evolutions connection type.
public class HandshakeInitiationEvent extends JsonEvent {

    public static final int PROTOCOL = 1;
    public static final String TYPE = "HANDSHAKE_INITIATION";

    public String COMMUNICATION_TYPE = "BETA_EVOLUTIONS";

    public String serverName;

    public String pluginVersion;

    public String tablistTopText;
    public String tablistBottomText;

    public HandshakeInitiationEvent() {
    }

    public HandshakeInitiationEvent(String serverName, String pluginVersion) {
        this.serverName = serverName;
        this.pluginVersion = pluginVersion;
    }

    public HandshakeInitiationEvent(String serverName, String pluginVersion, String tablistTopText, String tablistBottomText) {
        this.serverName = serverName;
        this.pluginVersion = pluginVersion;
        this.tablistTopText = tablistTopText;
        this.tablistBottomText = tablistBottomText;
    }


    @Override
    public int getProtocol() {
        return PROTOCOL;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public JsonObject toData() {
        JsonObject data = new JsonObject();
        data.addProperty("serverName", serverName);

        data.addProperty("communicationType", COMMUNICATION_TYPE);

        if(pluginVersion != null) {
            data.addProperty("pluginVersion", pluginVersion);
        }

        if (tablistTopText != null) {
            data.addProperty("tablistTopText", tablistTopText);
        }

        if (tablistBottomText != null) {
            data.addProperty("tablistBottomText", tablistBottomText);
        }

        return data;
    }

    @Override
    public void fromData(JsonObject data) {
        serverName = data.has("serverName") ? data.get("serverName").getAsString() : null;

        // Future use
        if(data.has("communicationType") && !data.get("communicationType").isJsonNull()) {
            COMMUNICATION_TYPE = data.get("communicationType").getAsString();
        }

        if(data.has("tablistTopText") && !data.get("tablistTopText").isJsonNull()) {
            tablistTopText = data.get("tablistTopText").getAsString();
        }

        if(data.has("tablistBottomText") && !data.get("tablistBottomText").isJsonNull()) {
            tablistBottomText = data.get("tablistBottomText").getAsString();
        }
    }
}