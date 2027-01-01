package org.retromc.evolutions.bukkit.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.retromc.evolutions.bukkit.EvolutionClientControl;
import org.retromc.evolutions.bukkit.voip.VoipPartyManager;
import org.retromc.evolutions.core.events.v1.VoipPartyEvent;

import java.util.*;

@SuppressWarnings("SameReturnValue")
public class VoipPartyCommands implements CommandExecutor {

    private final EvolutionClientControl plugin;
    private final VoipPartyManager partyManager;

    public VoipPartyCommands(EvolutionClientControl plugin, VoipPartyManager partyManager) {
        this.plugin = plugin;
        this.partyManager = partyManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this command.");
            return true;
        }

        if (args.length == 0) {
            showHelp(sender);
            return true;
        }

        Player player = (Player) sender;
        String sub = args[0].toLowerCase();

        switch (sub) {
            case "invite":  return handleInvite(player, args);
            case "accept":  return handleAccept(player);
            case "deny":
            case "decline": return handleDeny(player);
            case "leave":   return handleLeave(player);
            case "kick":    return handleKick(player, args);
            case "list":    return handleList(player);
            default:
                showHelp(sender);
                return true;
        }
    }

    private boolean handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /vparty invite <player>");
            return true;
        }

        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            player.sendMessage(ChatColor.RED + "[VParty] Player not found.");
            return true;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatColor.RED + "[VParty] You cannot invite yourself.");
            return true;
        }

        if (partyManager.isInParty(target.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] " + target.getName() + " is already in a party.");
            return true;
        }

        if (partyManager.hasPendingInvite(target.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] " + target.getName() + " already has a pending invite.");
            return true;
        }

        if (partyManager.isInParty(player.getUniqueId()) && !partyManager.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] Only the party leader can invite players.");
            return true;
        }

        boolean success = partyManager.invite(player.getUniqueId(), target.getUniqueId());
        if (!success) {
            player.sendMessage(ChatColor.RED + "[VParty] Could not send invite.");
            return true;
        }

        if (partyManager.isInParty(player.getUniqueId())) {
            sendPartyUpdate(partyManager.getPartyMembers(player.getUniqueId()));
        }

        player.sendMessage(ChatColor.GREEN + "[VParty] Invite sent to " + target.getName() + ".");
        target.sendMessage(ChatColor.YELLOW + "[VParty] " + player.getName() + " invited you to a VOIP party!");
        target.sendMessage(ChatColor.YELLOW + "[VParty] /vparty accept " + ChatColor.WHITE + "to join  " +
                ChatColor.YELLOW + "/vparty deny " + ChatColor.WHITE + "to decline.");
        return true;
    }

    private boolean handleAccept(Player player) {
        if (!partyManager.hasPendingInvite(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] You have no pending party invite.");
            return true;
        }

        UUID leaderUUID = partyManager.accept(player.getUniqueId());
        if (leaderUUID == null) {
            player.sendMessage(ChatColor.RED + "[VParty] The party no longer exists.");
            return true;
        }

        player.sendMessage(ChatColor.GREEN + "[VParty] You joined the party!");

        Set<UUID> members = partyManager.getPartyMembers(player.getUniqueId());
        sendPartyUpdate(members);

        for (UUID memberUUID : members) {
            if (memberUUID.equals(player.getUniqueId())) continue;
            Player member = plugin.getServer().getPlayer(memberUUID);
            if (member != null) {
                member.sendMessage(ChatColor.YELLOW + "[VParty] " + player.getName() + " joined the party!");
            }
        }
        return true;
    }

    private boolean handleDeny(Player player) {
        UUID inviterUUID = partyManager.deny(player.getUniqueId());
        if (inviterUUID == null) {
            player.sendMessage(ChatColor.RED + "[VParty] You have no pending party invite.");
            return true;
        }

        player.sendMessage(ChatColor.YELLOW + "[VParty] Invite declined.");

        Player inviter = plugin.getServer().getPlayer(inviterUUID);
        if (inviter != null) {
            inviter.sendMessage(ChatColor.YELLOW + "[VParty] " + player.getName() + " declined your invite.");
        }
        return true;
    }

    private boolean handleLeave(Player player) {
        if (!partyManager.isInParty(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] You are not in a party.");
            return true;
        }

        Set<UUID> affected = partyManager.leave(player.getUniqueId());
        player.sendMessage(ChatColor.YELLOW + "[VParty] You left the party.");
        sendPartyUpdateToPlayer(player, Collections.<VoipPartyEvent.PartyMember>emptyList());

        if (affected != null) {
            affected.remove(player.getUniqueId());
            for (UUID memberUUID : affected) {
                Player member = plugin.getServer().getPlayer(memberUUID);
                if (member != null) {
                    member.sendMessage(ChatColor.YELLOW + "[VParty] " + player.getName() + " left the party.");
                }
            }
            sendPartyUpdate(affected);
        }
        return true;
    }

    private boolean handleKick(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /vparty kick <player>");
            return true;
        }

        if (!partyManager.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] Only the party leader can kick players.");
            return true;
        }

        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            player.sendMessage(ChatColor.RED + "[VParty] Player not found.");
            return true;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatColor.RED + "[VParty] Use /vparty leave to disband your party.");
            return true;
        }

        Set<UUID> remaining = new HashSet<>(partyManager.getPartyMembers(player.getUniqueId()));
        boolean success = partyManager.kick(player.getUniqueId(), target.getUniqueId());

        if (!success) {
            player.sendMessage(ChatColor.RED + "[VParty] " + target.getName() + " is not in your party.");
            return true;
        }

        target.sendMessage(ChatColor.RED + "[VParty] You were kicked from the party.");
        sendPartyUpdateToPlayer(target, Collections.<VoipPartyEvent.PartyMember>emptyList());

        remaining.remove(target.getUniqueId());
        sendPartyUpdate(remaining);

        player.sendMessage(ChatColor.YELLOW + "[VParty] Kicked " + target.getName() + " from the party.");
        for (UUID memberUUID : remaining) {
            if (memberUUID.equals(player.getUniqueId())) continue;
            Player member = plugin.getServer().getPlayer(memberUUID);
            if (member != null) {
                member.sendMessage(ChatColor.YELLOW + "[VParty] " + target.getName() + " was kicked from the party.");
            }
        }
        return true;
    }

    private boolean handleList(Player player) {
        if (!partyManager.isInParty(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "[VParty] You are not in a party.");
            return true;
        }

        Set<UUID> members = partyManager.getPartyMembers(player.getUniqueId());
        player.sendMessage(ChatColor.GOLD + "[VParty] Party members (" + members.size() + "):");
        for (UUID memberUUID : members) {
            Player member = plugin.getServer().getPlayer(memberUUID);
            String name = member != null ? member.getName() : memberUUID.toString();
            boolean isLeader = partyManager.isLeader(memberUUID);
            player.sendMessage(ChatColor.GRAY + "  - " + ChatColor.WHITE + name +
                    (isLeader ? ChatColor.GOLD + " [Leader]" : ""));
        }
        return true;
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "VParty Commands:");
        sender.sendMessage(ChatColor.GRAY + "/vparty invite <player> " + ChatColor.WHITE + "- Invite to your VOIP party");
        sender.sendMessage(ChatColor.GRAY + "/vparty accept " + ChatColor.WHITE + "- Accept a party invite");
        sender.sendMessage(ChatColor.GRAY + "/vparty deny " + ChatColor.WHITE + "- Decline a party invite");
        sender.sendMessage(ChatColor.GRAY + "/vparty leave " + ChatColor.WHITE + "- Leave your current party");
        sender.sendMessage(ChatColor.GRAY + "/vparty kick <player> " + ChatColor.WHITE + "- Kick a player (leader only)");
        sender.sendMessage(ChatColor.GRAY + "/vparty list " + ChatColor.WHITE + "- List party members");
    }

    public void sendPartyUpdate(Set<UUID> memberUUIDs) {
        for (UUID uuid : memberUUIDs) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player == null || !player.isOnline()) continue;
            Set<UUID> currentMembers = partyManager.getPartyMembers(uuid);
            sendPartyUpdateToPlayer(player, buildMemberList(currentMembers));
        }
    }

    public void sendPartyUpdateToPlayer(Player player, List<VoipPartyEvent.PartyMember> members) {
        plugin.getEventTasks().sendPacket(player, new VoipPartyEvent(members));
    }

    private List<VoipPartyEvent.PartyMember> buildMemberList(Set<UUID> uuids) {
        List<VoipPartyEvent.PartyMember> list = new ArrayList<>();
        for (UUID uuid : uuids) {
            Player p = plugin.getServer().getPlayer(uuid);
            String name = p != null ? p.getName() : uuid.toString();
            list.add(new VoipPartyEvent.PartyMember(uuid, name));
        }
        return list;
    }
}
