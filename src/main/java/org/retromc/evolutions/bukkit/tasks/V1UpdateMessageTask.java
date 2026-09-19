package org.retromc.evolutions.bukkit.tasks;

import com.legacyminecraft.poseidon.network.connection.PlayerConnection;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;

import java.util.logging.Level;

public class V1UpdateMessageTask implements Runnable {
    private EvolutionClientControl plugin;

    public V1UpdateMessageTask(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }


    @Override
    public void run() {

        this.plugin.debugLogger(Level.INFO, "Running V1UpdateMessageTask to notify V1 users of upgrade.");

        for (Player player : Bukkit.getOnlinePlayers()) {
            final PlayerConnection connection = player.getConnection();
            if (connection == null) {
                continue;
            }

            // Poseidon owns the top bit of the login flags byte (plugin messaging support), so mask it off
            final int connectionType = connection.getConnectionFlags() & 0x7F;

            // 40 is Beta Evolutions V1
            if (connectionType == 40) {
                String updateMessage = "§cBeta Evolutions 1 has reached end of life. Please upgrade to Beta Evolutions 2 at §ehttps://evolutions.retromc.org §cto continue receiving updates and new features.";

                player.sendMessage(updateMessage);

                this.plugin.debugLogger(Level.INFO, "Sent an update message to " + player.getName() + " as they are using Beta Evolutions V1.");
            }
        }

        this.plugin.debugLogger(Level.INFO, "Completed V1UpdateMessageTask.");
    }
}
