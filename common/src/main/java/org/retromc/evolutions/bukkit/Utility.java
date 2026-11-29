package org.retromc.evolutions.bukkit;

import org.bukkit.command.CommandSender;

public class Utility {

    public static boolean hasPermission(CommandSender sender, String permission) {
        if (sender.isOp() || sender.hasPermission(permission)) {
            return true;
        } else {
            return false;

        }
    }
}
