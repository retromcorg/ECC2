package org.retromc.evolutions.bukkit.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;

public class PingCommand implements CommandExecutor {

    private final EvolutionClientControl plugin;

    public PingCommand(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.WHITE + "Pong!");
            return true;
        }

        Player player = (Player) sender;
        if (!plugin.getApi().isBetaEvoClient(player.getUniqueId())) {
            player.sendMessage(ChatColor.WHITE + "Pong!");
            return true;
        }

        long pingMs = plugin.getPingTracker().getSmoothedPingMs(player.getUniqueId());
        if (pingMs <= 0) {
            player.sendMessage(ChatColor.WHITE + "Pong!");
            return true;
        }

       ChatColor color = getPingColor(pingMs);
        player.sendMessage(ChatColor.WHITE + "Ping: " + color + pingMs + "ms");
        return true;
    }

    private ChatColor getPingColor(long pingMs) {
        if (pingMs <= 125){
            return ChatColor.GREEN;
        }
        if (pingMs <= 270) {
            return ChatColor.YELLOW;
        }
        if(pingMs <= 350){
            return ChatColor.RED;
        }
        return ChatColor.DARK_RED;
    }
}
