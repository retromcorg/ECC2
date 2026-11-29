package org.retromc.evolutions.bukkit.commands;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.Config;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.models.ClientStatus;

import java.util.UUID;

public class ClientStatusCommand implements CommandExecutor {

    private final EvolutionClientControl plugin;
    private final Config config;

    public ClientStatusCommand(EvolutionClientControl plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("evolutions.clientstatus") && !sender.isOp()) {
            sender.sendMessage("You do not have permission to execute this command.");
            return true;
        }

        if (args.length == 1) {
            Player target = Bukkit.getPlayer(args[0]);

            if (target == null) {
                sender.sendMessage("Player not found or not online.");
                return true;
            }

            sendPlayerStatus(sender, target);
            return true;
        }

        sender.sendMessage(ChatColor.GOLD + "--- Beta Evolutions Client Status (Online Players) ---");

        for (Player player : Bukkit.getOnlinePlayers()) {
            sendPlayerStatus(sender, player);
        }

        return true;
    }

    private void sendPlayerStatus(CommandSender sender, Player player) {
        UUID uuid = player.getUniqueId();
        ClientStatus status = plugin.getClientStatuses().get(uuid);

        if (status == null || !status.isBetaEvolutions()) {
            sender.sendMessage(ChatColor.RED + player.getName() + ChatColor.GRAY + " - Vanilla Client");
            return;
        }

        String version = status.getVersion() != null ? status.getVersion() : "Unknown";
        String javaVersion = status.getJavaVersion() != null ? status.getJavaVersion() : "Unknown";
        long pingMs = plugin.getPingTracker().getSmoothedPingMs(uuid);
        ChatColor pingColor = ChatColor.GRAY;
        String pingDisplay = "N/A";
        if (pingMs > 0) {
            pingColor = getPingColor(pingMs);
            pingDisplay = pingMs + "ms";
        }

        sender.sendMessage(ChatColor.GREEN + player.getName()
                + ChatColor.GRAY + " - BetaEvo Client"
                + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + "Client Version: " + ChatColor.AQUA + version
                + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + "Java: " + ChatColor.AQUA + javaVersion
                + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + "Ping: " + pingColor + pingDisplay);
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
