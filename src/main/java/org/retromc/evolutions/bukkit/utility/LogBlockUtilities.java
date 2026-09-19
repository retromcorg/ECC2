package org.retromc.evolutions.bukkit.utility;

import org.retromc.evolutions.core.events.v1.LogBlockLookupResultEvent;
import de.diddiz.LogBlock.BlockChange;

import java.util.ArrayList;
import java.util.List;

public class LogBlockUtilities {

//    public static List<LogBlockLookupResultEvent.Entry> convertFromLogBlock(
//            List<BlockChange> changes
//    ) {
//        if (changes == null) {
//            throw new IllegalArgumentException("BlockChange list is null");
//        }
//
//        List<LogBlockLookupResultEvent.Entry> entries = new ArrayList<>(changes.size());
//
//        for (BlockChange bc : changes) {
//            LogBlockLookupResultEvent.Entry entry = convertFromLogBlock(bc);
//            entries.add(entry);
//        }
//
//        return entries;
//    }

    public static LogBlockLookupResultEvent.Entry convertFromLogBlock(BlockChange bc) {
        // Return null if bc is null
        if (bc == null) {
            return null;
        }

        LogBlockLookupResultEvent.Entry entry = new LogBlockLookupResultEvent.Entry();

        entry.time = bc.date;
        entry.username = bc.playerName;

        if (bc.type == bc.replaced) {
            return null; // Ignore interactions, chests, etc.
        } else if (bc.type == 0) {
            // Change is a break event
            entry.action = 0;

            entry.blockId = bc.replaced;
            entry.blockData = bc.data;

            entry.replacedBlockId = 0;
            entry.replacedBlockData = 0;
        } else {
            // Change is a place event replacing air
            entry.action = 1;

            entry.blockId = bc.type;
            entry.blockData = bc.data;

            entry.replacedBlockId = bc.replaced;
            entry.replacedBlockData = 0;
        }

        if (bc.loc == null) {
            entry.x = entry.y = entry.z = 0;
//            throw new IllegalArgumentException("BlockChange location is null");
        } else {
            entry.x = bc.loc.getBlockX();
            entry.y = bc.loc.getBlockY();
            entry.z = bc.loc.getBlockZ();
        }

        return entry;
    }
}
