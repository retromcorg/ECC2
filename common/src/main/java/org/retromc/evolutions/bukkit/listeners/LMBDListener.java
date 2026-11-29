package org.retromc.evolutions.bukkit.listeners;

import com.johnymuffin.jban.beta.event.BanEvent;
import com.projectposeidon.api.PoseidonUUID;
import org.bukkit.event.EventHandler;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.platform.PlatformCustomListener;
import org.retromc.evolutions.core.events.v1.LMBDBanEvent;
import org.retromc.evolutions.core.protocol.FeatureVersions;

import java.util.logging.Level;

// PlatformCustomListener: Poseidon V1 only delivers custom events from other plugins to listeners with its marker.
public class LMBDListener implements PlatformCustomListener {
    private final EvolutionClientControl plugin;

    public LMBDListener(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBanEvent(BanEvent banEvent) {
        String playerName = PoseidonUUID.getPlayerUsernameFromUUID(banEvent.getTarget());
        String adminName = PoseidonUUID.getPlayerUsernameFromUUID(banEvent.getAdmin());

        // Print who was banned and by whom
        plugin.debugLogger(Level.INFO, "Player " + playerName + " was banned by " + adminName + " for reason: " + banEvent.getBanReason());

        LMBDBanEvent lmbdBanEvent = new LMBDBanEvent(
                banEvent.getTarget(),
                playerName,
                banEvent.getAdmin(),
                adminName,
                banEvent.getBanReason(),
                banEvent.getBanDuration(),
                banEvent.getBanId()
        );

        plugin.getEventTasks().sendJsonEventToAllEvoClients(lmbdBanEvent, FeatureVersions.LMBD, true);
    }
}
