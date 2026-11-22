package org.retromc.evolutions.bukkit.commands;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;

// /transfer <player> <host> [port]
public class TransferCommand implements CommandExecutor {

    private final EvolutionClientControl plugin;

    public TransferCommand(EvolutionClientControl plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(ChatColor.RED + "Usage: /" + label + " <player> <host> [port]");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found: " + args[0]);
            return true;
        }

        int port = 25565;
        if (args.length == 3) {
            try {
                port = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid port: " + args[2]);
                return true;
            }
        }

        boolean sent;
        try {
            sent = plugin.getApi().transfer(target, args[1], port);
        } catch (IllegalArgumentException e) {
            sender.sendMessage(ChatColor.RED + e.getMessage());
            return true;
        }

        if (sent) {
            sender.sendMessage(ChatColor.GREEN + "Transferring " + target.getName() + " to " + args[1] + ":" + port + ".");
        } else {
            sender.sendMessage(ChatColor.RED + target.getName() + " is not on a Beta Evolutions client that supports transfers (2.0.9 or newer).");
        }
        return true;
    }
}
