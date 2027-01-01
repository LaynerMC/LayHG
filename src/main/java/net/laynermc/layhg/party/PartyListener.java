package net.laynermc.layhg.party;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.laynermc.layhg.LayHG;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PartyListener implements Listener {
    private final LayHG plugin;
    private final PartyManager parties;
    public PartyListener(LayHG plugin, PartyManager parties){this.plugin=plugin;this.parties=parties;}
    @EventHandler(priority=EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event){
        if(!parties.isPartyChatOn(event.getPlayer().getUniqueId()))return;
        event.setCancelled(true);
        String message=net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(event.message());
        Bukkit.getScheduler().runTask(plugin,()->parties.sendChat(event.getPlayer(),message));
    }
    @EventHandler public void onQuit(PlayerQuitEvent event){parties.onQuit(event.getPlayer());}
    @EventHandler public void onJoin(PlayerJoinEvent event){parties.onJoin(event.getPlayer());}
}
