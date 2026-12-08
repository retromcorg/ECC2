package org.retromc.evolutions.bukkit.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;

public class PingAliasCommand extends Command {

    private final PluginCommand target;

    public PingAliasCommand(PluginCommand target) {
        super("ping");
        this.target = target;
        this.description = target.getDescription();
        this.usageMessage = "/ping";
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        CommandExecutor executor = target.getExecutor();
        return executor.onCommand(sender, target, label, args);
    }
}
