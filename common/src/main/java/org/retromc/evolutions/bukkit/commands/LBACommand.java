package org.retromc.evolutions.bukkit.commands;

import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.core.events.v1.LogBlockLookupResultEvent;
import de.diddiz.LogBlock.BlockChange;
import de.diddiz.LogBlock.LogBlock;
import de.diddiz.LogBlock.QueryParams;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControlAPI;
import org.retromc.evolutions.bukkit.EvolutionsAPI;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.retromc.evolutions.bukkit.utility.LogBlockUtilities.convertFromLogBlock;
import static org.retromc.evolutions.bukkit.Utility.hasPermission;

public class LBACommand implements CommandExecutor {
    private EvolutionClientControl plugin;
    private EvolutionsAPI api;

    public LBACommand(EvolutionClientControl plugin) {
        this.plugin = plugin;

        this.api = EvolutionClientControlAPI.get();
    }

    @Override
    public boolean onCommand(CommandSender commandSender, Command command, String s, String[] args) {
        // Permission Check
        if (!hasPermission(commandSender, "logblock.lookup")) {
            commandSender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }


        // Confirm LogBlock is enabled
        if (!Bukkit.getPluginManager().isPluginEnabled("LogBlock")) {
            commandSender.sendMessage(ChatColor.RED + "LogBlock is not enabled on this server.");
            return true;
        }

        long startTime = System.currentTimeMillis();

        // Get LogBlock instance
        final LogBlock logBlock = (LogBlock) Bukkit.getPluginManager().getPlugin("LogBlock");

        // Confirm the commandSender is a player
        if (!(commandSender instanceof org.bukkit.entity.Player)) {
            commandSender.sendMessage(ChatColor.RED + "Only players can use this command.");
            return true;
        }

        Player player = (Player) commandSender;

        // Confirm the player is using Beta Evolutions
        if (!api.isBetaEvoClient(player.getUniqueId())) {
            commandSender.sendMessage(ChatColor.RED + "You must be using Beta Evolutions 2 to use this command.");
            return true;
        }

        if(args.length == 0) {
            commandSender.sendMessage(ChatColor.RED + "Usage: /lba <parameters>");
            return true;
        }

        final List<String> argsList = new ArrayList<String>(Arrays.asList(args));

        if(argsList.get(0).equalsIgnoreCase("lookup")) {
            argsList.remove(0); // Remove the 'lookup' part if they used /lba lookup
        }

        QueryParams params;
        try {
            params = new QueryParams(logBlock, commandSender, argsList);
        } catch (IllegalArgumentException e) {
            commandSender.sendMessage(ChatColor.RED + e.getMessage());
            return true;
        }

        // Cancel if the player is trying to lookup chat events.
        // Matched by name because BlockChangeType.CHAT only exists in new LogBlock versions
        if (params.bct != null && "CHAT".equals(params.bct.name())) {
            commandSender.sendMessage(ChatColor.RED + "LogBlock Chat lookups aren't a function of LBA. Use " + ChatColor.YELLOW + "/lb lookup" + ChatColor.RED + " instead.");
            return true;
        }

        final String worldName = params.world.getName();

        // Set query params to include necessary data (Taken from LogBlock)
        params.needDate = true;
        params.needType = true;
        params.needData = true;
        params.needPlayer = true;
        params.needCoords = true;
        if (params.types.size() == 0 || params.types.contains(63) || params.types.contains(68))
            params.needSignText = true;
        if (params.types.size() == 0 || params.types.contains(23) || params.types.contains(54) || params.types.contains(61) || params.types.contains(62))
            params.needChestAccess = true;

        params.limit = 20000; // Set a high limit to allow for large lookups

        // Query must have a player or area specified to prevent huge lookups
        if (params.radius == -1 && params.players.size() == 0) {
            commandSender.sendMessage(ChatColor.RED + "You must specify at least a player or an area for the lookup to prevent huge queries.");
            return true;
        }

        // Check area size with no player specified
        if(params.radius > 200 && params.players.size() == 0) {
            commandSender.sendMessage(ChatColor.RED + "The specified area is too large for lookups without a player specified. Please reduce the area or specify a player.");
            return true;
        }

        // Execute the lookup asynchronously
        Bukkit.getScheduler().scheduleAsyncDelayedTask(plugin, () -> {
            Connection connection = null;
            Statement statement = null;
            ResultSet result = null;

            try {
                connection = logBlock.getConnection();
                statement = connection.createStatement();
                result = statement.executeQuery(params.getQuery());

                List<LogBlockLookupResultEvent.Entry> entries = new ArrayList<>();
                int serveReturned = 0;


                while (result.next()) {
                    serveReturned++;
                    final BlockChange blockChange = new BlockChange(result, params);
                    LogBlockLookupResultEvent.Entry entry = convertFromLogBlock(blockChange);

                    // Skip null entries as they are likely world interactions
                    if (entry == null) {
                        continue;
                    }

                    entries.add(entry);
                }

                // Move back to the main thread to call the event
                int serveReturned_ = serveReturned;
                Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> {

                    if(entries.isEmpty()) {
                        commandSender.sendMessage(ChatColor.YELLOW + "LogBlock lookup completed in " + (System.currentTimeMillis() - startTime) + " ms. No entries found.");
                        return;
                    }

                    int batchSendCount = 0;
                    long delay = 0L;

                    final String lookupID = UUID.randomUUID().toString();
                    int batchSize = 100; //TODO: Increase this value later

                    int totalBatches = (int) Math.ceil((double) entries.size() / batchSize);
                    for (int batchIndex = 0; batchIndex < totalBatches; batchIndex++) {
                        int startIndex = batchIndex * batchSize;
                        int endIndex = Math.min(startIndex + batchSize, entries.size());
                        List<LogBlockLookupResultEvent.Entry> batchEntries = entries.subList(startIndex, endIndex);

                        LogBlockLookupResultEvent event = new LogBlockLookupResultEvent(
                                lookupID,
                                worldName,
                                (batchIndex != totalBatches - 1),
                                batchEntries,
                                entries.size()
                        );

                        // Send the batch event to the player. Space them by 1 ticks to avoid flooding the client
                        int batchIndex_ = batchIndex;
                        Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> {
                            plugin.getEventTasks().sendPacket(player, event);

                            if(!event.hasMore) {
                                long totalTime = System.currentTimeMillis() - startTime;
                                commandSender.sendMessage(ChatColor.GREEN + "LogBlock lookup completed in " + totalTime + " ms. Found " + entries.size() + " entries.");

                                if(serveReturned_ == params.limit) {
                                    commandSender.sendMessage(ChatColor.YELLOW + "Note: The maximum number of entries (" + params.limit + ") was reached. Consider refining your lookup parameters to get more specific results.");
                                }
                            } else {
                                // Notify the player of incoming batches every 5 batches`
                            }

                        }, delay);
                        delay += 1L; // Space batches by 1 ticks
                    }
                });


            } catch (SQLException e) {
                commandSender.sendMessage(ChatColor.RED + "An error occurred while performing the LogBlock lookup.");
                e.printStackTrace();
            } finally {
                try {
                    if (result != null) result.close();
                    if (statement != null) statement.close();
                    if (connection != null) connection.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        });

        return true;
    }
}
