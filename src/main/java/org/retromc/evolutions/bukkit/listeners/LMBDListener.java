package org.retromc.evolutions.bukkit.listeners;

import com.johnymuffin.jban.beta.event.BanEvent;
import com.projectposeidon.api.PoseidonUUID;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.core.events.v1.LMBDBanEvent;

import java.util.logging.Level;

public class LMBDListener implements Listener {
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

        plugin.getEventTasks().sendJsonEventToAllEvoClients(lmbdBanEvent, "2.0.1", true);
    }
}
