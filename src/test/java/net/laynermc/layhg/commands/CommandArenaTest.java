package net.laynermc.layhg.commands;

import net.laynermc.layhg.PluginTestBase;
import net.laynermc.layhg.arena.Arena;
import net.laynermc.layhg.game.GameType;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.*;

/**
 * /sg arena: creating arenas, setting them up in a copy of the map and their games.
 *
 * @author Christian34
 */
class CommandArenaTest extends PluginTestBase {
    private PlayerMock admin;

    @BeforeEach
    void setUpAdmin() {
        admin = addAdmin("Admin");
    }

    private Arena arena(String name) {
        return plugin.getArenaManager().get(name);
    }

    @Test
    void createNeedsAMap() {
        execute(admin, "sg arena create a1");
        assertNull(arena("a1"));
        assertContains(messages(admin), "There is no map a1 in maps/");

        createMap("a1");
        execute(admin, "sg arena create a1");
        assertNotNull(arena("a1"));
        assertEquals(GameType.SURVIVAL_GAMES, arena("a1").getType());
        assertContains(messages(admin), "Arena a1 (Survival Games) has been created.");

        execute(admin, "sg arena create A1");
        assertContains(messages(admin), "There already is an arena called A1");
    }



    @Test
    void generatedArenasNeedNoMap() {
        execute(admin, "sg arena create gen --generate --seed 42");
        Arena arena = arena("gen");
        assertTrue(arena.isGenerated());
        assertEquals(42L, arena.getSeed());
        assertTrue(arena.isPlayable());
    }

    @Test
    void anArenaWithAGameIsPreparedForEditing() {
        createArena("a1", GameType.SURVIVAL_GAMES, 0);
        execute(admin, "sg arena a1 creategame");
        messages(admin);
        execute(admin, "sg arena a1 edit");
        assertContains(messages(admin), "Arena a1 has a game, so its map can't be changed right now.");
        assertNull(plugin.getArenaManager().getEditedArena(admin));
        assertNotNull(plugin.getGameManager().getGame(arena("a1")));

        // the click on the message: the game is removed while the map is edited
        execute(admin, "sg arena a1 edit --prepare");
        assertSame(arena("a1"), plugin.getArenaManager().getEditedArena(admin));
        assertNull(plugin.getGameManager().getGame(arena("a1")));
        assertContains(messages(admin), "The game of a1 is back as soon as you save the map: /sg arena save");

        execute(admin, "sg arena save");
        assertNotNull(plugin.getGameManager().getGame(arena("a1")), "the game is back");
        assertContains(messages(admin), "The game of arena a1 has been created.");
    }



    @Test
    void invalidNames() {
        execute(admin, "sg arena create a-b");
        assertContains(messages(admin), "Arena names have 1 to 32 letters");
    }

    @Test
    void onlyAdmins() {
        PlayerMock steve = addPlayer("Steve");
        execute(steve, "sg arena list");
        assertContains(messages(steve), "You do not have permission");
    }

    @Test
    void editingHappensInACopyOfTheMap() {
        createArena("a1", GameType.SURVIVAL_GAMES, 0);
        admin.getInventory().addItem(new ItemStack(Material.DIAMOND));
        execute(admin, "sg arena a1 lobby");
        assertContains(messages(admin), "Go into the map of the arena first: /sg arena a1 edit");

        execute(admin, "sg arena a1 edit");
        var editWorld = plugin.getArenaManager().getEditWorld(arena("a1"));
        assertNotNull(editWorld);
        assertEquals(editWorld, admin.getWorld());
        assertEquals(GameMode.CREATIVE, admin.getGameMode());
        assertTrue(admin.getInventory().isEmpty());

        admin.teleport(new Location(editWorld, 10.3, 70.5, -5.8, 30, 0));
        execute(admin, "sg arena a1 spawn add");
        admin.teleport(new Location(editWorld, -10, 70, 5));
        execute(admin, "sg arena a1 spawn add");
        execute(admin, "sg arena a1 lobby");
        assertContains(messages(admin), "The lobby has been set to -10 70 5.");
        assertEquals(2, arena("a1").getSpawnCount());
        Location spawn = arena("a1").getSpawns(editWorld).getFirst();
        assertEquals(10.5, spawn.getX(), "the middle of the block");
        assertEquals(70.5, spawn.getY(), "on a slab: the height of the feet");
        assertEquals(45, spawn.getYaw(), "looking straight");

        execute(admin, "sg arena save");
        assertEquals(world, admin.getWorld());
        assertTrue(admin.getInventory().contains(Material.DIAMOND));
        assertNull(plugin.getArenaManager().getEditWorld(arena("a1")));
        assertContains(messages(admin), "The map of arena a1 has been saved.");
    }

    @Test
    void lobbyWorldIsSetUpInACopy() {
        execute(admin, "sg lobby edit");
        assertContains(messages(admin), "There is no lobby world yet");
        execute(admin, "sg lobby setworld nope");
        assertContains(messages(admin), "There is no map nope in maps/");

        createMap("hub");
        execute(admin, "sg lobby setworld hub");
        assertContains(messages(admin), "The players wait in the lobby world maps/hub now");
        execute(admin, "sg lobby setspawn");
        assertContains(messages(admin), "Go into the lobby world first: /sg lobby edit");

        admin.getInventory().addItem(new ItemStack(Material.DIAMOND));
        execute(admin, "sg lobby edit");
        var editWorld = plugin.getArenaManager().getLobbyEditWorld();
        assertNotNull(editWorld);
        assertEquals(editWorld, admin.getWorld());
        assertEquals(GameMode.CREATIVE, admin.getGameMode());
        execute(admin, "sg lobby edit");
        assertContains(messages(admin), "You are already editing the lobby world");

        admin.teleport(new Location(editWorld, 5, 80, 5));
        execute(admin, "sg lobby setspawn");
        assertContains(messages(admin), "The spawn of the lobby world has been set to 5 80 5.");
        execute(admin, "sg lobby save");
        assertEquals(world, admin.getWorld());
        assertTrue(admin.getInventory().contains(Material.DIAMOND));
        assertNull(plugin.getArenaManager().getLobbyEditWorld());
        assertContains(messages(admin), "The lobby world has been saved.");

        execute(admin, "sg lobby remove");
        assertFalse(plugin.getArenaManager().getLobby().isSet());
    }

    @Test
    void playersWaitInTheLobbyWorld() {
        createMap("hub");
        execute(admin, "sg lobby setworld hub");
        var game = createGame("a1", GameType.SURVIVAL_GAMES, 2);
        assertFalse(arena("a1").usesLobbyWorld(), "the arena has a lobby of its own");
        PlayerMock steve = addPlayer("Steve");
        execute(steve, "sg join a1");
        assertEquals(game.getWorld(), steve.getWorld());
        execute(steve, "sg leave");

        execute(admin, "sg arena a1 lobby remove");
        assertTrue(arena("a1").usesLobbyWorld());
        execute(admin, "sg arena a1 info");
        assertContains(messages(admin), "Lobby: lobby world (maps/hub)");
        execute(steve, "sg join a1");
        var lobby = steve.getWorld();
        assertTrue(lobby.getName().startsWith("sg_lobby_a1_"), lobby.getName());
        assertTrue(game.hasWorld(lobby));
        assertEquals(game, plugin.getUser(steve).getGame());

        // every game has its own copy: the players of different games don't meet
        var other = createGame("a2", GameType.SURVIVAL_GAMES, 2);
        execute(admin, "sg arena a2 lobby remove");
        PlayerMock alex = addPlayer("Alex");
        execute(alex, "sg join a2");
        assertTrue(alex.getWorld().getName().startsWith("sg_lobby_a2_"), alex.getWorld().getName());
        assertFalse(game.hasWorld(alex.getWorld()));
        assertTrue(other.hasWorld(alex.getWorld()));

        game.start();
        assertEquals(game.getWorld(), steve.getWorld(), "the game is played in the map of the arena");
        assertEquals(game, plugin.getUser(steve).getGame());
        seconds(config().getInt("survival-games.start-countdown") + 1);
        assertNull(server.getWorld(lobby.getName()), "the copy of the lobby world is unloaded when the game begins");
        execute(steve, "sg leave");
        assertEquals(world, steve.getWorld());
    }

    @Test
    void spawnPoints() {
        createArena("a1", GameType.SURVIVAL_GAMES, 3);
        execute(admin, "sg arena a1 spawn list");
        assertContains(messages(admin), "Spawn points (3) of a1");

        execute(admin, "sg arena a1 spawn remove 5");
        assertContains(messages(admin), "There is no spawn point #5");
        execute(admin, "sg arena a1 spawn remove 1");
        assertEquals(2, arena("a1").getSpawnCount());

        execute(admin, "sg arena a1 spawn clear");
        assertEquals(2, arena("a1").getSpawnCount(), "needs --confirm");
        execute(admin, "sg arena a1 spawn clear --confirm");
        assertEquals(0, arena("a1").getSpawnCount());
    }



    @Test
    void spawnPointsLimitThePlayers() {
        createArena("a1", GameType.SURVIVAL_GAMES, 3);
        arena("a1").setPlayers(2, 10);
        assertEquals(3, arena("a1").getMaxPlayers());
        execute(admin, "sg arena a1 info");
        assertContains(messages(admin), "only 3 spawn points for 10 players");
    }

    @Test
    void gamesOfArenas() {
        createArena("a1", GameType.SURVIVAL_GAMES, 2);
        execute(admin, "sg arena a1 creategame");
        assertNotNull(plugin.getGameManager().getGame(arena("a1")));
        assertTrue(arena("a1").hasAutoGame());

        execute(admin, "sg arena a1 type survival-games");
        assertContains(messages(admin), "has a game or is being edited");
        assertEquals(GameType.SURVIVAL_GAMES, arena("a1").getType());
        execute(admin, "sg arena a1 delete --confirm");
        assertNotNull(arena("a1"));

        execute(admin, "sg arena a1 removegame");
        assertNull(plugin.getGameManager().getGame(arena("a1")));
        assertFalse(arena("a1").hasAutoGame());

        execute(admin, "sg arena a1 delete");
        assertNotNull(arena("a1"), "needs --confirm");
        execute(admin, "sg arena a1 delete --confirm");
        assertNull(arena("a1"));
    }



    @Test
    void autoGamesAreCreatedOnStart() {
        createArena("a1", GameType.SURVIVAL_GAMES, 2).setAutoGame(true);
        createArena("a2", GameType.SURVIVAL_GAMES, 2);
        plugin.getGameManager().createAutoGames();
        assertNotNull(plugin.getGameManager().getGame(arena("a1")));
        assertNull(plugin.getGameManager().getGame(arena("a2")));
    }



    @Test
    void unknownArena() {
        execute(admin, "sg arena nope info");
        assertContains(messages(admin), "There is no arena called nope");
    }

}
