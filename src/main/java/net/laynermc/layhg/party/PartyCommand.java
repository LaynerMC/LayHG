package net.laynermc.layhg.party;

import net.laynermc.layhg.LayHG;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.incendo.cloud.annotations.Argument;
import org.incendo.cloud.annotations.Command;
import org.incendo.cloud.annotations.CommandDescription;

public final class PartyCommand {
    private final PartyManager parties;
    public PartyCommand(PartyManager parties){this.parties=parties;}
    private Player target(Player sender,String name){Player p=Bukkit.getPlayerExact(name);if(p==null)sender.sendMessage("§8[§bParty§8] §cThat player is not online.");return p;}
    @Command("party")
    @CommandDescription("command_party_help")
    public void help(Player p){p.sendMessage("§8[§bParty§8] §b/party invite|accept|deny <player>");p.sendMessage("§b/party list|chat|leave|disband");p.sendMessage("§b/party promote|kick <player>");}
    @Command("party invite <player>")
    public void invite(Player p,@Argument("player") String name){Player t=target(p,name);if(t!=null)parties.invite(p,t);}
    @Command("party accept <player>")
    public void accept(Player p,@Argument("player") String name){Player t=target(p,name);if(t!=null)parties.accept(p,t);}
    @Command("party deny <player>")
    public void deny(Player p,@Argument("player") String name){Player t=target(p,name);if(t!=null)parties.deny(p,t);}
    @Command("party promote <player>")
    public void promote(Player p,@Argument("player") String name){Player t=target(p,name);if(t!=null)parties.promote(p,t);}
    @Command("party kick <player>")
    public void kick(Player p,@Argument("player") String name){Player t=target(p,name);if(t!=null)parties.kick(p,t);}
    @Command("party list")
    public void list(Player p){parties.list(p);}
    @Command("party chat")
    public void chat(Player p){parties.toggleChat(p);}
    @Command("party leave")
    public void leave(Player p){parties.leave(p);}
    @Command("party disband")
    public void disband(Player p){parties.disband(p);}
}
