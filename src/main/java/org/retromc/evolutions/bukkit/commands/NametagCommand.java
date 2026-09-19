package org.retromc.evolutions.bukkit.commands;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.events.EventTasks;
import org.retromc.evolutions.bukkit.nametag.NametagManager;
import org.retromc.evolutions.core.events.v1.PlayerListEvent;
import org.retromc.evolutions.core.utils.TagColor;

import java.util.Locale;
import java.util.StringJoiner;

public class NametagCommand implements CommandExecutor {
    private static final String BASE_PERMISSION = "evolutions.client.nametag";
    private static final String OTHERS_PERMISSION = "evolutions.client.nametag.others";

    private final EvolutionClientControl plugin;
    private final NametagManager nametagManager;
    private final EventTasks eventTasks;

    public NametagCommand(EvolutionClientControl plugin) {
        this.plugin = plugin;
        this.nametagManager = plugin.getNametagManager();
        this.eventTasks = plugin.getEventTasks();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        TagColor color = parseColor(args[0]);
        if (color == null && !isClearKeyword(args[0])) {
            sender.sendMessage(ChatColor.RED + "Unknown color '" + args[0] + "'.");
            sendUsage(sender);
            return true;
        }

        Player target;
        boolean settingOthers = args.length >= 2;
        if (settingOthers) {
            if (!sender.hasPermission(OTHERS_PERMISSION) && !sender.isOp()) {
                sender.sendMessage(ChatColor.RED + "You do not have permission to set other players' nametag colors.");
                return true;
            }

            target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found or not online.");
                return true;
            }
        } else {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Console must specify a player.");
                return true;
            }

            if (!sender.hasPermission(BASE_PERMISSION) && !sender.isOp()) {
                sender.sendMessage(ChatColor.RED + "You do not have permission to set your nametag color.");
                return true;
            }

            target = (Player) sender;
        }

        if (color != null && !nametagManager.canUseColor(target, color)) {
            sender.sendMessage(ChatColor.RED + target.getName() + " does not have permission for that nametag color.");
            return true;
        }
        if (color != null && !nametagManager.hasNametagPermission(target)) {
            sender.sendMessage(ChatColor.RED + target.getName() + " does not have permission to use nametag colors.");
            return true;
        }

        nametagManager.setColor(target.getUniqueId(), color);
        if (color == null) {
            sender.sendMessage(ChatColor.YELLOW + "Cleared nametag color for " + target.getName() + ".");
        } else {
            sender.sendMessage(ChatColor.GREEN + "Set nametag color for " + target.getName() + " to " + color.name() + ".");
        }

        PlayerListEvent playerListEvent = eventTasks.generatePlayerListEvent();
        eventTasks.sendJsonEventToAllEvoClients(playerListEvent);
        return true;
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "Usage: /nametag <color|clear> [player]");
        sender.sendMessage(ChatColor.GRAY + "Available colors: " + listColors());
    }

    private String listColors() {
        StringJoiner joiner = new StringJoiner(", ");
        for (TagColor color : TagColor.values()) {
            joiner.add(color.name().toLowerCase(Locale.ROOT));
        }
        return joiner.toString();
    }

    private TagColor parseColor(String input) {
        try {
            return TagColor.valueOf(input.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private boolean isClearKeyword(String input) {
        String value = input.toLowerCase(Locale.ROOT);
        return value.equals("clear") || value.equals("reset") || value.equals("none");
    }
}
