package net.laynermc.layhg.game;

import net.laynermc.layhg.FakeForms;
import net.laynermc.layhg.PluginTestBase;
import net.laynermc.layhg.arena.Arena;
import net.laynermc.layhg.stats.Stat;
import org.bukkit.Location;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The main menu (/sg), the menu of the games (/sg games) and the menus of the admins (/sg admin): the buttons do the
 * same as the commands.
 *
 * @author Christian34
 */
class MenusTest extends PluginTestBase {
    private final FakeForms forms = new FakeForms();
    private PlayerMock admin;
    private PlayerMock steve;

    @BeforeEach
    void setUpPlayers() {
        plugin.getStats().setExecutor(Runnable::run);
        config().set("survival-games.lobby-countdown", 1);
        config().set("survival-games.start-countdown", 1);
        config().set("survival-games.grace-period", 0);
        config().set("varo.start-countdown", 1);
        config().set("survival-games.map-voting.enabled", false);
        plugin.setBedrockForms(forms);
        admin = addAdmin("Admin");
        steve = addPlayer("Steve");
    }

    private void click(PlayerMock player, String button) {
        forms.click(player, button);
        server.getScheduler().performOneTick();
    }

    private void run(Game game) {
        for (int tick = 0; tick < 20 * 10 && game.getState() != GameState.RUNNING; tick++) {
            server.getScheduler().performOneTick();
        }
        assertEquals(GameState.RUNNING, game.getState());
    }

    // ---------------------------------------------------------------- main menu

    @Test
    void theMainMenuOfPlayers() {
        execute(steve, "sg");
        assertEquals("LayHG", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("Play", "Statistics", "Top players", "Achievements", "Cosmetics", "Replays", "Help"),
                forms.buttons());
        assertTrue(forms.lore("Help").contains("Version " + plugin.getPluginMeta().getVersion()));

        click(steve, "Help");
        assertFalse(messages(steve).isEmpty());
    }

    @Test
    void helpFindsCommandsWithoutTheirRoot() {
        execute(admin, "sg help arena");
        List<String> help = messages(admin);
        assertContains(help, "/sg arena");
        assertNotContains(help, "No results");
        execute(admin, "sg help sg arena");
        assertContains(messages(admin), "/sg arena");
        execute(admin, "sg help varo team");
        assertNotContains(messages(admin), "No results");
    }

    @Test
    void theConsoleGetsTheVersion() {
        execute(server.getConsoleSender(), "sg");
        assertContains(messages(server.getConsoleSender()), "LayHG v" + plugin.getPluginMeta().getVersion());
        assertTrue(forms.menus.isEmpty());
    }

    @Test
    void theMainMenuHidesWhatIsTurnedOff() {
        config().set("stats.enabled", false);
        config().set("replays.enabled", false);
        plugin.reload();
        execute(steve, "sg");
        assertEquals(List.of("Play", "Help"), forms.buttons());
    }

    @Test
    void adminsGetTheAdministration() {
        execute(admin, "sg");
        assertEquals("Administration", forms.buttons().getLast());
        click(admin, "Administration");
        assertEquals("Administration", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("New game", "Arenas", "Games", "Lobby world", "Settings", "Reload", "Back"), forms.buttons());

        execute(steve, "sg admin");
        assertContains(messages(steve), "permission");
    }

    @Test
    void playersInAGameCanLeaveInTheMainMenu() {
        createGame("arena1", GameType.SURVIVAL_GAMES, 4);
        execute(steve, "sg join arena1");
        execute(steve, "sg");
        assertEquals("Leave", forms.buttons().getFirst());
        assertFalse(forms.buttons().contains("Play"));
        click(steve, "Leave");
        assertNull(plugin.getUser(steve).getGame());
    }

    // ---------------------------------------------------------------- statistics



    @Test
    void newPlayersSeeEmptyStatistics() {
        execute(steve, "sg");
        click(steve, "Statistics");
        assertEquals("Games: 0", forms.lore("Total").getFirst());
        assertTrue(messages(steve).isEmpty());
    }



    // ---------------------------------------------------------------- games

    @Test
    void theMenuOfTheGamesJoinsAndWatches() {
        Game waiting = createGame("arena1", GameType.SURVIVAL_GAMES, 4);
        Game running = createGame("arena2", GameType.SURVIVAL_GAMES, 4);
        execute(addPlayer("Alex"), "sg join arena2");
        execute(addPlayer("Bob"), "sg join arena2");
        run(running);

        execute(steve, "sg");
        click(steve, "Play");
        assertEquals("Games", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("arena1", "arena2", "Back"), forms.buttons());
        assertEquals(List.of("Survival Games", "State: Lobby", "Players: 0/4", "", "Click to join"),
                forms.lore("arena1"));
        assertTrue(forms.lore("arena2").contains("Click to watch"));

        click(steve, "arena1");
        assertSame(waiting, plugin.getUser(steve).getGame());
        assertFalse(plugin.getUser(steve).isSpectator());

        execute(admin, "sg games");
        click(admin, "arena2");
        assertSame(running, plugin.getUser(admin).getGame());
        assertTrue(plugin.getUser(admin).isSpectator());
    }

    @Test
    void noGames() {
        execute(steve, "sg games");
        assertContains(messages(steve), "There are no games right now.");
        assertTrue(forms.menus.isEmpty());
    }

    // ---------------------------------------------------------------- arenas





    @Test
    void newArenasGetAFreeValidName() {
        assertEquals("castle", AdminMenus.freeName("castle", name -> false));
        assertEquals("my_world_1", AdminMenus.freeName("my world-1", name -> false));
        assertEquals("uhc_3", AdminMenus.freeName("uhc", name -> name.equals("uhc") || name.equals("uhc_2")));
        assertEquals(28, AdminMenus.freeName("a".repeat(40), name -> false).length());
    }

    @Test
    void theNumbersOfAnArenaAreChangedWithTheMenu() {
        Arena arena = createArena("castle", GameType.SURVIVAL_GAMES, 0);
        arena.setPlayers(2, 8);
        execute(admin, "sg admin");
        click(admin, "Arenas");
        click(admin, "castle");
        click(admin, "Setup");
        assertEquals("Setup of castle", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("Players needed", "Players at most", "Players per team", "World border", "Details", "Back"),
                forms.buttons());
        assertEquals(List.of("Value: 2", "Click to change"), forms.lore("Players needed"));

        click(admin, "Players at most");
        assertEquals("Players at most: 8", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("-5", "-1", "+1", "+5", "Back"), forms.buttons());
        assertEquals(List.of("Value: 13"), forms.lore("+5"));
        click(admin, "+5");
        assertEquals(13, arena.getMaxPlayers());
        assertEquals("Players at most: 13", FakeForms.plain(forms.last().getTitle()), "the menu is shown again");
        click(admin, "-1");
        assertEquals(12, arena.getMaxPlayers());
        assertEquals(2, arena.getMinPlayers());
        click(admin, "Back");

        // more players needed than there may be: the maximum follows
        click(admin, "Players needed");
        assertEquals(List.of("-1", "+1", "+5", "Back"), forms.buttons(), "not below 1");
        click(admin, "+5");
        click(admin, "+5");
        click(admin, "+5");
        assertEquals(17, arena.getMinPlayers());
        assertEquals(17, arena.getMaxPlayers());
        click(admin, "Back");

        click(admin, "Players per team");
        click(admin, "+1");
        assertEquals(2, arena.getTeamSize());
        click(admin, "Back");

        int border = arena.getBorderSize();
        click(admin, "World border");
        click(admin, "+100");
        click(admin, "-10");
        assertEquals(border + 90, arena.getBorderSize());
        click(admin, "Back");

        messages(admin);
        click(admin, "Details");
        assertContains(messages(admin), "World border: " + (border + 90));
        execute(admin, "sg admin");
        click(admin, "Arenas");
        click(admin, "castle");
        click(admin, "Setup");
        click(admin, "Back");
        assertEquals("Arena castle", FakeForms.plain(forms.last().getTitle()));
    }

    // ---------------------------------------------------------------- lobby world

    @Test
    void theLobbyWorldIsSetUpWithTheMenu() {
        createMap("hub");
        execute(admin, "sg admin");
        assertTrue(forms.lore("Lobby world").contains("Map: none"));
        click(admin, "Lobby world");
        assertEquals("Lobby world", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("Choose the world", "Back"), forms.buttons());

        click(admin, "Choose the world");
        assertEquals("Choose the lobby world", FakeForms.plain(forms.last().getTitle()));
        assertTrue(forms.buttons().contains("hub"));
        assertEquals("a map in maps/", forms.lore("hub").getFirst());
        click(admin, "hub");
        assertTrue(plugin.getArenaManager().getLobby().isSet());
        assertEquals("hub", plugin.getArenaManager().getLobby().getMapName());
        assertEquals(List.of("Edit the lobby world", "Choose the world", "Remove the lobby world", "Back"),
                forms.buttons());
        assertTrue(forms.lore("Choose the world").contains("Now: hub"));

        click(admin, "Edit the lobby world");
        assertTrue(plugin.getArenaManager().isEditingLobby(admin));
        execute(admin, "sg admin");
        assertTrue(forms.lore("Lobby world").contains("Map: hub"));
        click(admin, "Lobby world");
        assertEquals(List.of("Set the spawn", "Save the lobby world", "Back"), forms.buttons());
        messages(admin);
        click(admin, "Set the spawn");
        assertFalse(messages(admin).isEmpty());
        click(admin, "Save the lobby world");
        assertFalse(plugin.getArenaManager().isEditingLobby(admin));
        assertTrue(forms.buttons().contains("Edit the lobby world"), "the menu is shown again");

        click(admin, "Remove the lobby world");
        assertFalse(plugin.getArenaManager().getLobby().isSet());
        assertEquals(List.of("Choose the world", "Back"), forms.buttons());
    }

    // ---------------------------------------------------------------- controlling games

    @Test
    void aGameIsControlledWithTheMenu() {
        Game game = createGame("arena1", GameType.SURVIVAL_GAMES, 4);
        PlayerMock alex = addPlayer("Alex");
        execute(steve, "sg join arena1");
        execute(admin, "sg admin");
        click(admin, "Games");
        assertEquals(List.of("arena1", "Back"), forms.buttons());
        click(admin, "arena1");
        assertEquals("Game arena1", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("Start", "Start anyway", "Players", "Stop", "Back"), forms.buttons());
        assertEquals(List.of("Players: 1 (needed: 2)"), forms.lore("Start"));

        click(admin, "Start");
        assertContains(messages(admin), "The game can't start");
        assertEquals(GameState.LOBBY, game.getState());

        execute(alex, "sg join arena1");
        click(admin, "Start anyway");
        run(game);

        execute(admin, "sg admin");
        click(admin, "Games");
        click(admin, "arena1");
        assertEquals(List.of("Deathmatch", "Players", "Watch", "Stop", "Back"), forms.buttons());
    }

    @Test
    void anAdminWaitingInALobbyWatchesAnotherGame() {
        Game game = createGame("arena1", GameType.SURVIVAL_GAMES, 4);
        Game other = createGame("arena2", GameType.SURVIVAL_GAMES, 4);
        PlayerMock alex = addPlayer("Alex");
        execute(steve, "sg join arena1");
        execute(alex, "sg join arena1");
        run(game);
        execute(admin, "sg join arena2");
        assertSame(other, plugin.getUser(admin).getGame());

        execute(admin, "sg admin");
        click(admin, "Games");
        click(admin, "arena1");
        assertTrue(forms.buttons().contains("Watch"), forms.buttons().toString());
        click(admin, "Watch");

        assertSame(game, plugin.getUser(admin).getGame());
        assertTrue(plugin.getUser(admin).isSpectator());
        assertTrue(other.getParticipants().isEmpty(), "he has left the lobby");

        // not in the game he watches
        execute(admin, "sg admin");
        click(admin, "Games");
        click(admin, "arena1");
        assertFalse(forms.buttons().contains("Watch"));
    }

    @Test
    void playersOfAGameAreRevivedWithTheMenu() {
        config().set("survival-games.deathmatch.players", 0);
        Game game = createGame("arena1", GameType.SURVIVAL_GAMES, 4);
        PlayerMock alex = addPlayer("Alex");
        PlayerMock bob = addPlayer("Bob");
        execute(steve, "sg join arena1");
        execute(alex, "sg join arena1");
        execute(bob, "sg join arena1");
        run(game);
        bob.setHealth(0);
        bob.respawn();
        server.getScheduler().performOneTick();
        assertFalse(game.getParticipant(bob.getUniqueId()).isAlive());

        execute(admin, "sg admin");
        click(admin, "Games");
        click(admin, "arena1");
        assertEquals(List.of("Alive: 2/3"), forms.lore("Players"));
        click(admin, "Players");
        assertEquals("Players in arena1", FakeForms.plain(forms.last().getTitle()));
        assertEquals(List.of("Alex", "Steve", "Bob", "Back"), forms.buttons(), "alive first, then by name");
        assertEquals(List.of("alive", "Kills: 0"), forms.lore("Steve"));
        assertEquals(List.of("out", "Kills: 0", "Click to revive"), forms.lore("Bob"));

        click(admin, "Bob");
        assertTrue(game.getParticipant(bob.getUniqueId()).isAlive());
        assertEquals(List.of("alive", "Kills: 0"), forms.lore("Bob"), "the menu is shown again");

        click(admin, "Back");
        click(admin, "Stop");
        assertContains(messages(admin), "has been stopped");
    }



}
