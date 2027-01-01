package net.laynermc.layhg.party;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.laynermc.layhg.LayHG;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PartyListener implements Listener {
    private final PartyManager parties;
    public PartyListener(PartyManager parties){this.parties=parties;}
    @EventHandler(priority=EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event){if(parties.isPartyChatOn(event.getPlayer().getUniqueId())){event.setCancelled(true);parties.sendChat(event.getPlayer(),net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(event.message()));}}
    @EventHandler public void onQuit(PlayerQuitEvent event){parties.onQuit(event.getPlayer());}
    @EventHandler public void onJoin(PlayerJoinEvent event){parties.onJoin(event.getPlayer());}
}
