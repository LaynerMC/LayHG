package net.laynermc.layhg.listeners;

import net.laynermc.layhg.LayHG;
import net.laynermc.layhg.game.Game;
import net.laynermc.layhg.user.GamePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Players teleported out of the worlds of their game (its map, the lobby world) or of the map they edit (e.g. by another plugin) leave it and
 * get their things back.
 *
 * @author Christian34
 */
public class TeleportListener implements Listener {
    private final LayHG plugin;

    public TeleportListener(LayHG plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        World to = e.getTo().getWorld();
        Player player = e.getPlayer();
        if (to.equals(e.getFrom().getWorld())) return;
        GamePlayer gamePlayer = plugin.getUser(player);
        Game game = gamePlayer.getGame();
        if (game != null && !game.hasWorld(to)) {
            game.leave(gamePlayer, Game.LeaveReason.COMMAND);
            return;
        }
        World edited = plugin.getArenaManager().getEditWorld(player);
        if (edited != null && !to.equals(edited)) plugin.getArenaManager().stopEditing(gamePlayer);
    }

}
