package org.retromc.evolutions.bukkit.voip;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class VoipPartyManager {

    // invitee UUID > inviter UUID
    private final Map<UUID, UUID> pendingInvites = new ConcurrentHashMap<>();
    private final Map<UUID, Long> inviteTimestamps = new ConcurrentHashMap<>();

    // member UUID > leader UUID
    private final Map<UUID, UUID> memberToLeader = new ConcurrentHashMap<>();

    // leader UUID > full set of member UUIDs (includes leader)
    private final Map<UUID, Set<UUID>> partyMembers = new ConcurrentHashMap<>();

    private static final long INVITE_EXPIRY_MS = 60_000L;

    public boolean invite(UUID inviterUUID, UUID inviteeUUID) {
        if (isInParty(inviteeUUID)) return false;
        if (pendingInvites.containsKey(inviteeUUID)) return false;

        if (!isInParty(inviterUUID)) {
            Set<UUID> members = ConcurrentHashMap.newKeySet();
            members.add(inviterUUID);
            partyMembers.put(inviterUUID, members);
            memberToLeader.put(inviterUUID, inviterUUID);
        }

        if (!isLeader(inviterUUID)) return false;

        pendingInvites.put(inviteeUUID, inviterUUID);
        inviteTimestamps.put(inviteeUUID, System.currentTimeMillis());
        return true;
    }

    public UUID accept(UUID inviteeUUID) {
        UUID inviterUUID = pendingInvites.remove(inviteeUUID);
        inviteTimestamps.remove(inviteeUUID);
        if (inviterUUID == null || !isInParty(inviterUUID)) return null;

        UUID leaderUUID = memberToLeader.get(inviterUUID);
        partyMembers.get(leaderUUID).add(inviteeUUID);
        memberToLeader.put(inviteeUUID, leaderUUID);
        return leaderUUID;
    }

    public UUID deny(UUID inviteeUUID) {
        inviteTimestamps.remove(inviteeUUID);
        return pendingInvites.remove(inviteeUUID);
    }

    public Set<UUID> leave(UUID playerUUID) {
        if (!isInParty(playerUUID)) return null;

        UUID leaderUUID = memberToLeader.get(playerUUID);
        Set<UUID> affected = new HashSet<>(getPartyMembers(playerUUID));

        if (playerUUID.equals(leaderUUID)) {
            disbandParty(leaderUUID);
        } else {
            memberToLeader.remove(playerUUID);
            Set<UUID> members = partyMembers.get(leaderUUID);
            if (members != null) {
                members.remove(playerUUID);
                if (members.size() <= 1) {
                    disbandParty(leaderUUID);
                }
            }
        }

        return affected;
    }

    public boolean kick(UUID kickerUUID, UUID targetUUID) {
        if (!isLeader(kickerUUID)) return false;
        if (!isInParty(targetUUID)) return false;
        if (!memberToLeader.get(targetUUID).equals(kickerUUID)) return false;

        memberToLeader.remove(targetUUID);
        Set<UUID> members = partyMembers.get(kickerUUID);
        if (members != null) {
            members.remove(targetUUID);
            if (members.size() <= 1) {
                disbandParty(kickerUUID);
            }
        }
        return true;
    }

    public void disbandParty(UUID leaderUUID) {
        Set<UUID> members = partyMembers.remove(leaderUUID);
        if (members != null) {
            for (UUID uuid : members) {
                memberToLeader.remove(uuid);
            }
        }
    }

    public boolean isInParty(UUID uuid) {
        return memberToLeader.containsKey(uuid);
    }

    public boolean isLeader(UUID uuid) {
        UUID leader = memberToLeader.get(uuid);
        return uuid.equals(leader);
    }

    public boolean isInSameParty(UUID a, UUID b) {
        if (!isInParty(a) || !isInParty(b)) return false;
        return memberToLeader.get(a).equals(memberToLeader.get(b));
    }

    public Set<UUID> getPartyMembers(UUID uuid) {
        if (!isInParty(uuid)) return Collections.emptySet();
        UUID leaderUUID = memberToLeader.get(uuid);
        Set<UUID> members = partyMembers.get(leaderUUID);
        return members != null ? new HashSet<>(members) : Collections.emptySet();
    }

    public UUID getInviter(UUID inviteeUUID) {
        return pendingInvites.get(inviteeUUID);
    }

    public boolean hasPendingInvite(UUID uuid) {
        return pendingInvites.containsKey(uuid);
    }

    public void cleanupExpiredInvites() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = inviteTimestamps.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            if (now - entry.getValue() > INVITE_EXPIRY_MS) {
                pendingInvites.remove(entry.getKey());
                it.remove();
            }
        }
    }
}
