package com.christian34.survivalgames.commands;

import com.christian34.survivalgames.Debug;
import com.christian34.survivalgames.SurvivalGames;
import com.christian34.survivalgames.arena.Arena;
import com.christian34.survivalgames.game.Game;
import com.christian34.survivalgames.game.GameState;
import com.christian34.survivalgames.game.GameTeam;
import com.christian34.survivalgames.game.GameType;
import com.christian34.survivalgames.game.Participant;
import com.christian34.survivalgames.game.RoundGame;
import com.christian34.survivalgames.game.SurvivalGame;
import com.christian34.survivalgames.game.Teams;
import com.christian34.survivalgames.lib.Tasks;
import com.christian34.survivalgames.lib.lang.I;
import com.christian34.survivalgames.lib.lang.LangText;
import com.christian34.survivalgames.modules.ArenaEvents;
import com.christian34.survivalgames.modules.Quell;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.annotation.specifier.Greedy;
import org.incendo.cloud.annotations.Argument;
import org.incendo.cloud.annotations.Command;
import org.incendo.cloud.annotations.CommandDescription;
import org.incendo.cloud.annotations.Flag;
import org.incendo.cloud.annotations.Permission;
import org.incendo.cloud.annotations.suggestion.Suggestions;
import org.incendo.cloud.context.CommandContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import static com.christian34.survivalgames.commands.CommandSurvivalGames.ADMIN;
import static com.christian34.survivalgames.commands.CommandSurvivalGames.ROOT;

/**
 * /sg game &lt;arena&gt;: admins start, stop and reset the game of an arena, revive players, give strikes (Varo) and
 * manage its teams.
 *
 * @author LaynerMC
 */
public class CommandGame {
    static final String GAME = ROOT + " game <arena>";

    private static SurvivalGames plugin() {
        return SurvivalGames.getInstance();
    }

    private static void send(CommandSender sender, LangText message, Object... arguments) {
        sender.sendMessage(I.prefixed(sender, message, arguments));
    }

    /**
     * @return the game of the arena, null if it has none (the sender got a message)
     */
    @Nullable
    private static Game game(CommandSender sender, Arena arena) {
        Game game = plugin().getGameManager().getGame(arena);
        if (game == null) send(sender, LangText.NO_GAME_IN_ARENA, arena.getName());
        return game;
    }

    /**
     * starts the game right away (also during the lobby countdown)
     *
     * @param force also with fewer players than min-players
     */
    public static void start(CommandSender sender, Game game, boolean force) {
        Component denial = game.checkStart(force);
        if (denial != null) {
            send(sender, LangText.CANNOT_START, denial);
            return;
        }
        game.broadcast(LangText.GAME_STARTING, sender.getName());
        game.start();
        if (!(sender instanceof Player player) || !game.isMember(player)) {
            send(sender, LangText.GAME_STARTED_BY_YOU, game.getArena().getName());
        }
        // the players leave again on the first tick
    }

    @Command(GAME + " start")
    @CommandDescription("command_game_start")
    @Permission(ADMIN)
    public void startCmd(CommandSender sender, @Argument("arena") Arena arena, @Flag("force") boolean force) {
        Game game = game(sender, arena);
        if (game != null) start(sender, game, force);
    }

    @Command(GAME + " stop")
    @CommandDescription("command_game_stop")
    @Permission(ADMIN)
    public void stopCmd(CommandSender sender, @Argument("arena") Arena arena) {
        Game game = game(sender, arena);
        if (game == null) return;
        // a new round of Survival Games if the arena gets one on start
        boolean nextRound = arena.hasAutoGame() || plugin().getNetworkManager().isGameServer();
        plugin().getGameManager().stopGame(game, nextRound);
        send(sender, LangText.GAME_STOPPED_ADMIN, arena.getName());
    }

    @Command(GAME + " create")
    @CommandDescription("command_game_create")
    @Permission(ADMIN)
    public void createCmd(CommandSender sender, @Argument("arena") Arena arena) {
        CommandArena.createGame(sender, arena);
    }

    @Suggestions("out-players")
    public List<String> outPlayers(CommandContext<CommandSender> context, String input) {
        Arena arena = context.getOrDefault("arena", null);
        Game game = arena == null ? null : plugin().getGameManager().getGame(arena);
        if (game == null) return List.of();
        return game.getParticipants().stream().filter(p -> !p.isAlive()).map(Participant::getName).toList();
    }

    @Command(GAME + " revive <player>")
    @CommandDescription("command_game_revive")
    @Permission(ADMIN)
    public void reviveCmd(CommandSender sender, @Argument("arena") Arena arena,
                          @Argument(value = "player", suggestions = "out-players") String name) {
        Game game = game(sender, arena);
        if (game == null) return;
        Participant participant = game.findParticipant(name);
        if (participant == null) {
            send(sender, LangText.PLAYER_NOT_FOUND);
            return;
        }
        if (participant.isAlive()) {
            send(sender, LangText.PLAYER_NOT_OUT, participant.getName());
            return;
        }
        if (game.getState() != GameState.RUNNING) {
            send(sender, LangText.NOT_RUNNING);
            return;
        }
        game.revive(participant);
        game.broadcast(LangText.PLAYER_REVIVED, participant.getName());
        if (!(sender instanceof Player player) || !game.isMember(player)) {
            send(sender, LangText.PLAYER_REVIVED, participant.getName());
        }
    }

    @Command(GAME + " deathmatch")
    @CommandDescription("command_game_deathmatch")
    @Permission(ADMIN)
    public void deathmatchCmd(CommandSender sender, @Argument("arena") Arena arena) {
        Game game = game(sender, arena);
        if (game == null) return;
        if (!(game instanceof RoundGame round)) {
            send(sender, LangText.ONLY_SURVIVAL_GAMES);
            return;
        }
        if (round.getState() != GameState.RUNNING || round.isFinalPhase()) {
            send(sender, LangText.NOT_RUNNING);
            return;
        }
        round.startDeathmatch();
    }

    // ---------------------------------------------------------------- quells and Gamemaker events

    @Suggestions("quell-rules")
    public List<String> quellRules(CommandContext<CommandSender> context, String input) {
        return plugin().getQuell().getRules();
    }

    @Command(GAME + " quell [rule]")
    @CommandDescription("command_game_quell")
    @Permission(ADMIN)
    public void quellCmd(CommandSender sender, @Argument("arena") Arena arena,
                         @Argument(value = "rule", suggestions = "quell-rules") @Nullable String rule) {
        if (arena.getType() != GameType.SURVIVAL_GAMES) {
            send(sender, LangText.ONLY_SURVIVAL_GAMES);
            return;
        }
        Quell quell = plugin().getQuell();
        if (rule == null) {
            send(sender, LangText.QUELL_RULES, String.join(", ", quell.getRules()));
            return;
        }
        String name = quell.find(rule);
        if (name == null) {
            send(sender, LangText.QUELL_UNKNOWN_RULE, rule, String.join(", ", quell.getRules()));
            return;
        }
        Game game = plugin().getGameManager().getGame(arena);
        if (game instanceof SurvivalGame sg && sg.getState() == GameState.LOBBY) {
            // the round that waits for players
            sg.setQuell(name);
            send(sender, LangText.QUELL_SET, arena.getName(), Quell.describe(name));
        } else {
            quell.choose(arena, name);
            send(sender, LangText.QUELL_SET_NEXT, arena.getName(), Quell.describe(name));
        }
    }

    @Suggestions("arena-events")
    public List<String> arenaEvents(CommandContext<CommandSender> context, String input) {
        return Stream.of(ArenaEvents.Event.values()).map(ArenaEvents.Event::getKey).toList();
    }

    @Command(GAME + " event <event>")
    @CommandDescription("command_game_event")
    @Permission(ADMIN)
    public void eventCmd(CommandSender sender, @Argument("arena") Arena arena,
                         @Argument(value = "event", suggestions = "arena-events") String name) {
        Game game = game(sender, arena);
        if (game == null) return;
        ArenaEvents.Event event = ArenaEvents.Event.parse(name);
        if (event == null) {
            send(sender, LangText.ARENA_EVENT_UNKNOWN, name);
        } else if (!plugin().getArenaEvents().start(game, event)) {
            send(sender, LangText.NOT_RUNNING);
        } else if (!(sender instanceof Player player) || !game.isMember(player)) {
            send(sender, LangText.ARENA_EVENT_STARTED, event.getKey(), arena.getName());
        }
    }

    // ---------------------------------------------------------------- teams

    @Command(GAME + " teams")
    @CommandDescription("command_game_teams")
    @Permission(ADMIN)
    public void teamsCmd(CommandSender sender, @Argument("arena") Arena arena) {
        Game game = game(sender, arena);
        if (game != null) CommandTeam.list(sender, game);
    }

    /**
     * @return false if the teams can't be changed anymore (the sender got a message)
     */
    private static boolean checkLobby(CommandSender sender, Game game) {
        if (game.getState() == GameState.LOBBY) return true;
        send(sender, LangText.TEAMS_LOCKED);
        return false;
    }

    @Command(GAME + " team create <name> [color]")
    @CommandDescription("command_game_team_create")
    @Permission(ADMIN)
    public void teamCreateCmd(CommandSender sender, @Argument("arena") Arena arena, @Argument("name") String name,
                              @Argument(value = "color", suggestions = "team-colors") @Nullable String colorName) {
        Game game = game(sender, arena);
        if (game == null || !checkLobby(sender, game)) return;
        NamedTextColor color = Teams.parseColor(colorName);
        if (colorName != null && color == null) {
            send(sender, LangText.INVALID_COLOR, colorName);
            return;
        }
        if (!Teams.NAME.matcher(name).matches()) {
            send(sender, LangText.TEAM_NAME_INVALID);
            return;
        }
        GameTeam team = game.createTeam(name, color);
        if (team == null) {
            send(sender, LangText.TEAM_EXISTS, name);
            return;
        }
        send(sender, LangText.TEAM_CREATED_ADMIN, team.getDisplayName(), arena.getName(), team.getName());
    }

    @Command(GAME + " team add <team> <player>")
    @CommandDescription("command_game_team_add")
    @Permission(ADMIN)
    public void teamAddCmd(CommandSender sender, @Argument("arena") Arena arena, @Argument("team") GameTeam team,
                           @Argument("player") String name) {
        Game game = game(sender, arena);
        if (game == null || !checkLobby(sender, game)) return;
        UUID uuid;
        String playerName;
        Participant participant = game.findParticipant(name);
        if (participant != null) {
            uuid = participant.getUuid();
            playerName = participant.getName();
        } else {
            Player online = Bukkit.getPlayerExact(name);
            OfflinePlayer player = online != null ? online : Bukkit.getOfflinePlayerIfCached(name);
            if (player == null || player.getName() == null) {
                send(sender, LangText.PLAYER_NOT_FOUND);
                return;
            }
            uuid = player.getUniqueId();
            playerName = player.getName();
        }
        if (!game.addToTeam(uuid, playerName, team)) {
            send(sender, LangText.PLAYER_NOT_IN_GAME, playerName, arena.getName());
            return;
        }
        send(sender, LangText.TEAM_PLAYER_ADDED, playerName, team.getDisplayName());
    }

    @Command(GAME + " team remove <player>")
    @CommandDescription("command_game_team_remove")
    @Permission(ADMIN)
    public void teamRemoveCmd(CommandSender sender, @Argument("arena") Arena arena, @Argument("player") String name) {
        Game game = game(sender, arena);
        if (game == null || !checkLobby(sender, game)) return;
        Participant participant = game.findParticipant(name);
        GameTeam team = participant == null ? null : game.leaveTeam(participant.getUuid());
        if (team == null) {
            send(sender, LangText.PLAYER_NOT_IN_TEAM, name);
            return;
        }
        send(sender, LangText.TEAM_PLAYER_REMOVED, participant.getName(), team.getDisplayName());
    }

    @Command(GAME + " team delete <team>")
    @CommandDescription("command_game_team_delete")
    @Permission(ADMIN)
    public void teamDeleteCmd(CommandSender sender, @Argument("arena") Arena arena, @Argument("team") GameTeam team) {
        Game game = game(sender, arena);
        if (game == null || !checkLobby(sender, game)) return;
        game.deleteTeam(team);
        send(sender, LangText.TEAM_DELETED, team.getDisplayName());
    }

}
