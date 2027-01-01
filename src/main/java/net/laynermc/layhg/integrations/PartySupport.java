package net.laynermc.layhg.integrations;

import net.laynermc.layhg.LayHG;
import net.laynermc.layhg.game.Game;
import net.laynermc.layhg.party.PartyManager;
import org.bukkit.entity.Player;
import java.util.UUID;

/** Native party integration, following the in-memory party model used by TheTowers. */
public final class PartySupport {
    private final PartyManager manager;
    public PartySupport(LayHG plugin) { this.manager = new PartyManager(plugin); }
    public PartyManager getManager() { return manager; }
    public UUID getTeamParty(Player player) { return manager.getTeamParty(player); }
    public boolean canControlTeam(Player player) { return manager.canControlTeam(player); }
    public java.util.List<Player> getFollowers(Player leader) { return manager.getFollowers(leader); }
    public int getPartySize(Player player) { return manager.getPartySize(player); }
    public void onLeaderJoined(Player leader, Game game) { manager.onLeaderJoined(leader, game); }
    public void reload() { manager.reload(); }
}
