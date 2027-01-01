package net.laynermc.layhg.party;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class Party {
    private final List<UUID> members = new ArrayList<>();
    private final Set<UUID> memberSet = new LinkedHashSet<>();
    public Party(UUID leader) { members.add(leader); memberSet.add(leader); }
    public UUID getLeader() { return members.isEmpty() ? null : members.get(0); }
    public List<UUID> getMembers() { return Collections.unmodifiableList(members); }
    public int size() { return members.size(); }
    public boolean isLeader(UUID id) { return !members.isEmpty() && members.get(0).equals(id); }
    public boolean isMember(UUID id) { return memberSet.contains(id); }
    public boolean addMember(UUID id) { if (!memberSet.add(id)) return false; members.add(id); return true; }
    public boolean removeMember(UUID id) { if (!memberSet.remove(id)) return false; members.remove(id); return true; }
    public boolean promote(UUID id) { if (!memberSet.contains(id) || isLeader(id)) return false; members.remove(id); members.add(0,id); return true; }
    public List<Player> onlineMembers() { List<Player> out=new ArrayList<>(); for(UUID id:members){Player p=Bukkit.getPlayer(id);if(p!=null)out.add(p);} return out; }
}
