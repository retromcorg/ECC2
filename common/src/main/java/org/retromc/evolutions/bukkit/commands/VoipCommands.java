package org.retromc.evolutions.bukkit.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.voip.VoipMuteManager;
import org.retromc.evolutions.bukkit.voip.VoipRelayServer;

import static org.retromc.evolutions.bukkit.Utility.hasPermission;

public class VoipCommands implements CommandExecutor {
    private static final String PERMISSION = "evolutions.relay";

    private final EvolutionClientControl plugin;
    private final VoipRelayServer relayServer;
    private final VoipMuteManager muteManager;

    public VoipCommands(EvolutionClientControl plugin, VoipRelayServer relayServer, VoipMuteManager muteManager) {
        this.plugin = plugin;
        this.relayServer = relayServer;
        this.muteManager = muteManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!hasPermission(sender, PERMISSION)) {
            sender.sendMessage(ChatColor.RED + "[VOIP] No permission!");
            return true;
        }

        if (args.length == 0) {
            showHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "status":
                return handleStatus(sender);
            case "stats":
                return handleStats(sender);
            case "mute":
                return handleMute(sender, args);
            case "unmute":
                return handleUnmute(sender, args);
            default:
                showHelp(sender);
                return true;
        }
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "VOIP Commands:");
        sender.sendMessage(ChatColor.GRAY + "/voip status " + ChatColor.WHITE + "- Show simple relay status");
        sender.sendMessage(ChatColor.GRAY + "/voip stats " + ChatColor.WHITE + "- Show detailed statistics");
        sender.sendMessage(ChatColor.GRAY + "/voip mute <player> [duration] " + ChatColor.WHITE + "- Mute player (e.g., 10m, 1h)");
        sender.sendMessage(ChatColor.GRAY + "/voip unmute <player> " + ChatColor.WHITE + "- Unmute player");
    }

    private boolean handleStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "[VOIP] Server Status:");
        sender.sendMessage(ChatColor.GRAY + "Port: " + ChatColor.WHITE + relayServer.getPort());
        sender.sendMessage(ChatColor.GRAY + "Active Clients: " + ChatColor.WHITE + relayServer.getActiveClientCount());
        sender.sendMessage(ChatColor.GRAY + "Packets Relayed: " + ChatColor.WHITE + relayServer.getPacketsRelayed());
        sender.sendMessage(ChatColor.GRAY + "Muted Players: " + ChatColor.WHITE + muteManager.getMutedCount());
        return true;
    }

    private boolean handleStats(CommandSender sender) {
        int activeClients = relayServer.getActiveClientCount();

        sender.sendMessage(ChatColor.GOLD + "=== VOIP Relay Statistics ===");
        sender.sendMessage(ChatColor.YELLOW + "Server Info:");
        sender.sendMessage(ChatColor.GRAY + "  Port: " + ChatColor.WHITE + relayServer.getPort());
        sender.sendMessage("");
        sender.sendMessage(ChatColor.YELLOW + "Connection Stats:");
        sender.sendMessage(ChatColor.GRAY + "  Active Clients: " + ChatColor.WHITE + activeClients);
        sender.sendMessage(ChatColor.GRAY + "  Muted Players: " + ChatColor.WHITE + muteManager.getMutedCount());
        sender.sendMessage("");
        sender.sendMessage(ChatColor.YELLOW + "Packet Stats:");
        sender.sendMessage(ChatColor.GRAY + "  Total Received: " + ChatColor.WHITE + relayServer.getPacketsReceived());
        sender.sendMessage(ChatColor.GRAY + "  Voice Packets: " + ChatColor.WHITE + relayServer.getVoicePacketsReceived());
        sender.sendMessage(ChatColor.GRAY + "  Heartbeats: " + ChatColor.WHITE + relayServer.getHeartbeatsReceived());
        sender.sendMessage(ChatColor.GRAY + "  Packets Relayed: " + ChatColor.WHITE + relayServer.getPacketsRelayed());
        sender.sendMessage("");

        if (activeClients > 0) {
            sender.sendMessage(ChatColor.YELLOW + "Connected Clients:");
            for (String clientKey : relayServer.getClientKeys()) {
                sender.sendMessage(ChatColor.GRAY + "  - " + ChatColor.WHITE + clientKey);
            }
        } else {
            sender.sendMessage(ChatColor.GRAY + "No active clients currently connected.");
        }

        return true;
    }

    private boolean handleMute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /voip mute <player> [duration]");
            return true;
        }

        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "[VOIP] Player not found!");
            return true;
        }

        long durationMillis = 0;
        String durationString = "permanently";
        if (args.length >= 3) {
            try {
                durationMillis = parseDuration(args[2]);
                durationString = "for " + args[2];
            } catch (IllegalArgumentException e) {
                sender.sendMessage(ChatColor.RED + "[VOIP] Invalid duration! Use examples: 10m, 2h, 1d");
                return true;
            }
        }

        muteManager.mute(target.getName(), durationMillis);
        plugin.getVoipService().setCanTalk(target, false);

        sender.sendMessage(ChatColor.YELLOW + "[VOIP] Muted " + target.getName() + " " + durationString + ".");
        target.sendMessage(ChatColor.RED + "[VOIP] You have been voice muted " + durationString + "!");
        return true;
    }

    private boolean handleUnmute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /voip unmute <player>");
            return true;
        }

        // The player may be offline, in which case the name has to be given in full
        Player target = plugin.getServer().getPlayer(args[1]);
        String unmuted = muteManager.unmute(target != null ? target.getName() : args[1]);
        if (unmuted == null) {
            sender.sendMessage(ChatColor.RED + "[VOIP] " + (target != null ? target.getName() : args[1]) + " is not voice muted.");
            return true;
        }

        sender.sendMessage(ChatColor.YELLOW + "[VOIP] Unmuted " + unmuted);
        if (target != null) {
            plugin.getVoipService().setCanTalk(target, true);
            target.sendMessage(ChatColor.GREEN + "[VOIP] You have been voice unmuted!");
        }
        return true;
    }

    // NumberFormatException is an IllegalArgumentException, so a bad number is reported the same way as a bad unit
    private long parseDuration(String input) throws IllegalArgumentException {
        long multiplier;
        if (input.endsWith("m")) multiplier = 60L * 1000;
        else if (input.endsWith("h")) multiplier = 60L * 60 * 1000;
        else if (input.endsWith("d")) multiplier = 24L * 60 * 60 * 1000;
        else throw new IllegalArgumentException("Invalid duration unit");

        long amount = Long.parseLong(input.substring(0, input.length() - 1));
        if (amount <= 0 || amount > Long.MAX_VALUE / multiplier) {
            throw new IllegalArgumentException("Duration out of range");
        }
        return amount * multiplier;
    }
}
