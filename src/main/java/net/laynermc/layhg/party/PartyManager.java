package net.laynermc.layhg.party;

import net.laynermc.layhg.LayHG;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class PartyManager {
    private final LayHG plugin;
    private final Map<UUID,Party> parties=new HashMap<>();
    private final Map<UUID,Map<UUID,Long>> invites=new HashMap<>();
    private final Map<UUID,Map<UUID,Long>> rejectCooldowns=new HashMap<>();
    private final Set<UUID> chatOn=ConcurrentHashMap.newKeySet();
    private int maxSize=4, inviteSeconds=60, rejectCooldownSeconds=300;
    public PartyManager(LayHG plugin){this.plugin=plugin;reload();}
    public void reload(){var c=plugin.getFileManager().getConfigFile();maxSize=Math.max(2,c.getInt("parties.max-size"));inviteSeconds=Math.max(10,c.getInt("parties.invite-expire-seconds"));rejectCooldownSeconds=Math.max(0,c.getInt("parties.invite-cooldown-seconds"));}
    public Party getParty(UUID id){return parties.get(id);}
    public Party getParty(Player p){return getParty(p.getUniqueId());}
    public boolean isPartyChatOn(UUID id){return chatOn.contains(id);}
    public UUID getTeamParty(Player p){Party party=getParty(p);return party==null||!plugin.getFileManager().getConfigFile().getBoolean("parties.same-team")?null:party.getLeader();}
    public List<Player> getFollowers(Player leader){Party party=getParty(leader);if(party==null||!party.isLeader(leader.getUniqueId())||!plugin.getFileManager().getConfigFile().getBoolean("parties.join-together"))return List.of();return party.onlineMembers().stream().filter(member->!member.equals(leader)).toList();}
    public int getPartySize(Player player){Party party=getParty(player);return party==null?1:party.size();}
    public boolean canControlTeam(Player p){Party party=getParty(p);return party==null||!plugin.getFileManager().getConfigFile().getBoolean("parties.same-team")||party.isLeader(p.getUniqueId());}
    private String prefix(){return "§8[§bParty§8] §7";}
    private void msg(Player p,String s){p.sendMessage(LegacyComponentSerializer.legacySection().deserialize(prefix()+s));}
    private Party ensure(Player p){Party party=getParty(p.getUniqueId());if(party==null){party=new Party(p.getUniqueId());parties.put(p.getUniqueId(),party);}return party;}
    private void broadcast(Party party,String message){for(Player p:party.onlineMembers())msg(p,message);}
    private void removeParty(Party party,String message){for(UUID id:party.getMembers()){parties.remove(id);chatOn.remove(id);Player p=Bukkit.getPlayer(id);if(p!=null)msg(p,message);}}
    public void invite(Player from,Player to){
        if(from.equals(to)){msg(from,"You cannot invite yourself.");return;}
        Party party=ensure(from);
        if(getParty(to)!=null){msg(from,"That player is already in a party.");return;}
        if(party.size()>=maxSize){msg(from,"Your party is full ("+maxSize+").");return;}
        invites.computeIfAbsent(to.getUniqueId(),k->new HashMap<>()).put(from.getUniqueId(),System.currentTimeMillis()+inviteSeconds*1000L);
        msg(from,"Invite sent to "+to.getName()+".");
        to.sendMessage(Component.text(prefix()+from.getName()+" invited you. ").append(Component.text("[ACCEPT]",NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/party accept "+from.getName()))).append(Component.text(" ")).append(Component.text("[DENY]",NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/party deny "+from.getName()))));
    }
    public void accept(Player target,Player inviter){
        Map<UUID,Long> pending=invites.get(target.getUniqueId());Long expiry=pending==null?null:pending.get(inviter.getUniqueId());
        if(expiry==null||expiry<System.currentTimeMillis()){msg(target,"That invitation expired or does not exist.");return;}
        Party party=getParty(inviter);if(party==null||getParty(target)!=null||party.size()>=maxSize){msg(target,"You cannot join that party.");return;}
        pending.remove(inviter.getUniqueId());party.addMember(target.getUniqueId());parties.put(target.getUniqueId(),party);broadcast(party,target.getName()+" joined the party.");
    }
    public void deny(Player target,Player inviter){Map<UUID,Long> pending=invites.get(target.getUniqueId());if(pending==null||pending.remove(inviter.getUniqueId())==null){msg(target,"No pending invitation from that player.");return;}msg(target,"Invitation rejected.");msg(inviter,""+target.getName()+" rejected your invitation.");}
    public void list(Player p){Party party=getParty(p);if(party==null){msg(p,"You are not in a party.");return;}msg(p,"Party ("+party.size()+"/"+maxSize+"):");for(UUID id:party.getMembers()){Player online=Bukkit.getPlayer(id);msg(p,(party.isLeader(id)?"§b✦ §f":"§7• §f")+(online==null?id.toString().substring(0,8):online.getName()));}}
    public void toggleChat(Player p){if(getParty(p)==null){msg(p,"You are not in a party.");return;}if(!chatOn.add(p.getUniqueId()))chatOn.remove(p.getUniqueId());msg(p,"Party chat "+(chatOn.contains(p.getUniqueId())?"§aON":"§cOFF"));}
    public boolean sendChat(Player sender,String message){Party party=getParty(sender);if(party==null||!chatOn.contains(sender.getUniqueId()))return false;Component line=LegacyComponentSerializer.legacySection().deserialize("§8[§bParty§8] §f"+sender.getName()+"§8: §7"+message);for(Player member:party.onlineMembers())member.sendMessage(line);return true;}
    public void promote(Player leader,Player target){Party party=getParty(leader);if(party==null||!party.isLeader(leader.getUniqueId())){msg(leader,"Only the party leader can do that.");return;}if(!party.promote(target.getUniqueId())){msg(leader,"That player is not a member of your party.");return;}broadcast(party,target.getName()+" is now the party leader.");}
    public void kick(Player leader,Player target){Party party=getParty(leader);if(party==null||!party.isLeader(leader.getUniqueId())){msg(leader,"Only the party leader can do that.");return;}if(target.equals(leader)||!party.removeMember(target.getUniqueId())){msg(leader,"That player is not a party member.");return;}parties.remove(target.getUniqueId());chatOn.remove(target.getUniqueId());msg(target,"You were removed from the party.");broadcast(party,target.getName()+" was kicked.");if(party.size()==1)removeParty(party,"Your party was disbanded.");}
    public void leave(Player p){Party party=getParty(p);if(party==null){msg(p,"You are not in a party.");return;}if(party.isLeader(p.getUniqueId())){removeParty(party,"The party was disbanded.");return;}party.removeMember(p.getUniqueId());parties.remove(p.getUniqueId());chatOn.remove(p.getUniqueId());broadcast(party,p.getName()+" left the party.");if(party.size()==1)removeParty(party,"Your party was disbanded.");}
    public void disband(Player p){Party party=getParty(p);if(party==null){msg(p,"You are not in a party.");return;}if(!party.isLeader(p.getUniqueId())){msg(p,"Only the party leader can disband it.");return;}removeParty(party,"The party was disbanded.");}
    public void onQuit(Player p){chatOn.remove(p.getUniqueId());}
    public void onJoin(Player p){Party party=getParty(p);if(party!=null)broadcast(party,p.getName()+" reconnected.");}
    public void onLeaderJoined(Player leader, net.laynermc.layhg.game.Game game){
        Party party=getParty(leader);if(party==null||!party.isLeader(leader.getUniqueId()))return;
        if(!plugin.getFileManager().getConfigFile().getBoolean("parties.join-together"))return;
        for(Player member:party.onlineMembers()){if(member.equals(leader))continue;var user=plugin.getUser(member);if(user.getGame()!=null)continue;if(game.getState()!=net.laynermc.layhg.game.GameState.LOBBY||game.getParticipants().size()>=game.getMaxPlayers())break;game.join(user);}
    }
}
