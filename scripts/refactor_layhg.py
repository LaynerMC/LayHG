from pathlib import Path
import re
import shutil

ROOT = Path(".")
OLD_PACKAGE = "com.christian34.survivalgames"
NEW_PACKAGE = "net.laynermc.layhg"

def read(path):
    return Path(path).read_text(encoding="utf-8")

def write(path, content):
    Path(path).write_text(content, encoding="utf-8")

def replace_between(content, start, end, replacement, label):
    first = content.find(start)
    last = content.find(end, first + len(start)) if first >= 0 else -1
    if first < 0 or last < 0:
        raise RuntimeError(f"Could not isolate {label}")
    return content[:first] + replacement + content[last:]

# Relocate all main and test sources to the LaynerMC namespace.
for source_root in (Path("src/main/java") / OLD_PACKAGE.replace(".", "/"),
                    Path("src/test/java") / OLD_PACKAGE.replace(".", "/")):
    if not source_root.exists():
        continue
    target_root = source_root.parents[2] / "net/laynermc/layhg"
    if target_root.exists():
        shutil.rmtree(target_root)
    target_root.parent.mkdir(parents=True, exist_ok=True)
    shutil.move(str(source_root), str(target_root))
    old_parent = source_root.parents[1]
    if old_parent.exists():
        shutil.rmtree(old_parent)

main_root = Path("src/main/java/net/laynermc/layhg")
old_main = main_root / "SurvivalGames.java"
if old_main.exists():
    old_main.rename(main_root / "LayHG.java")
command_file = main_root / "commands/CommandSurvivalGames.java"
if command_file.exists():
    command_file.rename(main_root / "commands/CommandLayHG.java")

for base in (Path("src/main/java"), Path("src/test/java")):
    if not base.exists():
        continue
    for path in base.rglob("*.java"):
        content = read(path)
        content = content.replace(OLD_PACKAGE, NEW_PACKAGE)
        content = content.replace("SurvivalGames", "LayHG")
        content = content.replace("@author LaynerMC",
                                  "@author Christian34 (original work); modifications by LaynerMC")
        write(path, content)

# Keep only the English, Survival Games metrics implementation.
usage_path = main_root / "UsageStats.java"
usage = read(usage_path)
usage = usage.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
usage = re.sub(r'    /\*\*\n     \* @return the scenarios of UHC[\s\S]*?(?=    /\*\*\n     \* @return the players \(without spectators\))', "", usage)
usage = re.sub(r'    Map<String, Integer> varoDays\(\) \{[\s\S]*?\n    \}\n', "", usage)
usage = usage.replace("static final int BSTATS_ID = 34655;", "static final int BSTATS_ID = 0;")
write(usage_path, usage)

# Remove UHC/Varo-only runtime integrations from shared systems.
def edit(path, fn):
    p = main_root / path
    if p.exists():
        write(p, fn(read(p)))

edit("lib/Sidebar.java", lambda s:
    s.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
     .replace("        updateHealth(board, game);\n", "")
     .replace("                if (game instanceof VaroGame varo) lines.add(i18n(LangText.SCOREBOARD_DAY, varo.getDay()));\n", "")
     .replace("                    if (!participant.getStrikes().isEmpty()) {\n                        lines.add(i18n(LangText.SCOREBOARD_STRIKES, participant.getStrikes().size()));\n                    }\n", "")
     .replace("                    if (game instanceof VaroGame varo && participant.isAlive()) {\n                        lines.add(i18n(LangText.SCOREBOARD_TIME_LEFT, Game.formatTime(varo.getSessionTime(participant))));\n                    }\n", "")
     .replace("    /**\n     * UHC (uhc.health-in-tab): the hearts of the players alive in the tab list, once the game has started - set every\n     * second (the health criteria only updates a player whose health changes, the others would have no hearts)\n     */\n", "")
     .replace("    private void updateHealth(Scoreboard board, Game game) {\n        boolean show = game.getType() == GameType.UHC && game.getState() != GameState.LOBBY\n                && game.settings().getBoolean(\"health-in-tab\");", "    private void updateHealth(Scoreboard board, Game game) {\n        boolean show = false;")
)

edit("modules/Fallen.java", lambda s:
    s.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
     .replace(" || game instanceof VaroGame", "")
)

# Offline NPCs existed exclusively for Varo offline-player simulation.
offline = main_root / "modules/OfflineNpc.java"
if offline.exists():
    offline.unlink()
edit("LayHG.java", lambda s:
    s.replace(f"import {NEW_PACKAGE}.modules.OfflineNpc;\n", "")
     .replace("    private OfflineNpc offlineNpc;\n", "")
     .replace("        this.offlineNpc = new OfflineNpc(this);\n", "")
     .replace(", offlineNpc, replays", ", replays")
     .replace("        if (offlineNpc != null) offlineNpc.removeAll();\n", "")
     .replace("    public OfflineNpc getOfflineNpc() {\n        return offlineNpc;\n    }\n\n", "")
)

# Varo-specific placeholders are no longer exposed.
def clean_placeholders(s):
    s = s.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
    s = re.sub(r'            case "day" -> game instanceof VaroGame[\s\S]*?: "0";\n', "", s)
    s = re.sub(r'            case "time_left" -> game instanceof VaroGame[\s\S]*?: "";\n', "", s)
    s = s.replace('            case "opens" -> opens(status);\n', "")
    s = s.replace('            case "opens" -> opens(ServerStatus.of(game));\n', "")
    s = re.sub(r'    /\*\*\n     \* @return when a Varo[\s\S]*?    private static String opens\(ServerStatus status\) \{\n        return status\.opens\(\) == null \? "" : VaroGame\.formatOpening\(status\.opens\(\)\);\n    \}\n', "", s)
    return s
edit("integrations/Placeholders.java", clean_placeholders)

# Remove obsolete settings validators.
def clean_settings(s):
    s = s.replace(f"import {NEW_PACKAGE}.game.PlayHours;\n", "")
    s = s.replace(f"import {NEW_PACKAGE}.game.UhcGame;\n", "")
    s = re.sub(r'    private static final List<String> STRIKES = .*?;\n', "", s)
    if "private static final Map<String, Predicate<String>> LISTS = Map.of();" in s:
        return s
    return replace_between(s, "    /**\n     * the lists that can be changed, with the check of an entry\n     */",
                           "    private static ConfigFile config()",
                           "    private static final Map<String, Predicate<String>> LISTS = Map.of();\n\n",
                           "legacy settings validators")
edit("commands/CommandSettings.java", clean_settings)

# Arena setup is now always Survival Games; no Varo or UHC world special cases.
def clean_arena_command(s):
    s = s.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
    s = re.sub(r'        // UHC is played in a new world every round \(unless a map is given\)\n        if \(type == GameType\.UHC[\s\S]*?\n        \}\n', "", s)
    s = s.replace("send(player, game instanceof VaroGame ? LangText.EDIT_VARO_IN_USE : LangText.EDIT_GAME_IN_USE,",
                  "send(player, LangText.EDIT_GAME_IN_USE,")
    return s
edit("commands/CommandArena.java", clean_arena_command)

edit("game/SignManager.java", lambda s:
    s.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
     .replace("        if (status.opens() != null && status.isRunning()) {\n            return i18n(LangText.SIGN_STATUS_OPENS, VaroGame.formatOpening(status.opens()));\n        }\n", "")
)

edit("stats/Achievements.java", lambda s:
    re.sub(r'            if \(game\.getType\(\) == GameType\.VARO\) \{\n                unlock\(member, name, Achievement\.VARO_SURVIVOR\);\n                if \(participant\.getStrikes\(\)\.isEmpty\(\)\) unlock\(member, name, Achievement\.VARO_SPOTLESS\);\n            \}\n', "", s)
)

# Remove the two Varo-only achievement enum constants.
achievement_path = main_root / "stats/Achievement.java"
achievement = read(achievement_path)
start = achievement.find("    /**\n     * won a Varo alive")
end = achievement.find("    /**\n     * the kills in one game", start)
if start >= 0 and end > start:
    before = achievement[:start].rstrip()
    if before.endswith(","):
        before = before[:-1]
    achievement = before + ";\n\n" + achievement[end:]
write(achievement_path, achievement)

# Simplify replay recording to the Survival Games round lifecycle.
replay_path = main_root / "replay/Replays.java"
replay = read(replay_path)
replay = replay.replace(f"import {NEW_PACKAGE}.game.Backups;\n", "")
replay = replay.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
replay = replay.replace("import org.bukkit.configuration.file.YamlConfiguration;\n", "")
replay = replay.replace('    private static final String VARO_DAY = "-day-";\n', "")
replay = re.sub(r'    /\*\*\n     \* the recordings of the Varos that were stopped today[\s\S]*?    private final Map<String, Recording> suspended = new HashMap<>\(\);\n', "", replay)
replay = re.sub(r'            \} else if \(age % 20 == 0 && game instanceof VaroGame[\s\S]*?            \} else if \(age % SAVE_INTERVAL', '            } else if (age % SAVE_INTERVAL', replay)
replay = replace_between(
    replay, "    @Nullable\n    private Recorder start(Game game) {", "\n    private boolean isRecorded",
    '''    @Nullable
    private Recorder start(Game game) {
        World world = game.getGameWorld().getWorld();
        if (world == null) return null;
        Arena arena = game.getArena();
        String name = arena.getName() + "-" + LocalDateTime.now().format(STAMP);
        String id = name;
        for (int number = 2; getFile(id).exists() || isRecorded(id); number++) {
            id = name + "-" + number;
        }
        Location center = arena.getCenter(world);
        Recording recording = new Recording(new Recording.Info(id, arena.getName(), game.getType(),
                arena.isGenerated() ? null : arena.getMapName(), world.getSeed(), System.currentTimeMillis(), 0,
                null, null, center.getX(), center.getY(), center.getZ(), null, List.of()));
        Recorder recorder = new Recorder(game, recording);
        recorders.put(game, recorder);
        return recorder;
    }
''', "replay start method")
replay = re.sub(r'            if \(game instanceof VaroGame varo\) \{\n                // started again on the same day \(after a reset\)[\s\S]*?            \}\n', "", replay)
replay = re.sub(r'        // a Varo that is stopped \(e\.g\. the server restarts\) goes on today\n        boolean goesOn = game instanceof VaroGame varo && game\.getState\(\) == GameState\.RUNNING\n                && varo\.today\(\)\.equals\(recording\.getInfo\(\)\.day\(\)\);\n        if \(goesOn\) suspended\.put\(key\(id\), recording\);\n', "", replay)
replay = replay.replace("save(goesOn ? recording.copy() : recording, () -> {", "save(recording, () -> {")
replay = replay.replace("        suspended.remove(key(id));\n", "")
replay = replace_between(replay, "    public boolean canWatch(CommandSender sender, Recording.Info info) {",
                         "\n    private boolean isInUse",
                         "    public boolean canWatch(CommandSender sender, Recording.Info info) {\n        return true;\n    }\n", "replay access control")
replay = re.sub(r'        if \(!canWatch\(player, info\)\) \{\n            player\.sendMessage\(I\.prefixed\(player, LangText\.REPLAY_RUNNING_VARO\)\);\n            return;\n        \}\n', "", replay)
replay = replace_between(
    replay, "    private void load(Recording.Info info, String key) {", "\n    private void run(Runnable task)",
    '''    private void load(Recording.Info info, String key) {
        File file = getFile(info.id());
        File map = info.map() == null ? null : new File(FileManager.getMapsFolder(), info.map());
        if (map != null && !map.isDirectory()) {
            fail(key, "the map '" + info.map() + "' doesn't exist anymore", null);
            return;
        }
        GameWorld gameWorld = new GameWorld(map, info.seed(),
                "replay_" + (++worlds) + "_" + Integer.toHexString((int) (System.nanoTime() & 0xFFFF)), false);
        File folder = gameWorld.getWorldFolder();
        executor.execute(() -> {
            Recording recording;
            try {
                synchronized (fileLock) {
                    recording = Recording.read(file);
                }
            } catch (IOException | RuntimeException ex) {
                FileManager.deleteDirectory(folder);
                run(() -> fail(key, String.valueOf(ex.getMessage()), ex));
                return;
            }
            run(() -> open(key, recording, gameWorld));
        });
    }
''', "replay load method")
replay = re.sub(r'    /\*\*\n     \* unpacks the world of a backup of a Varo[\s\S]*?    static void unzipWorld\(File backup, File folder\) throws IOException \{[\s\S]*?    \}\n', "", replay)
replay = replay.replace("private void open(String key, Recording recording, GameWorld gameWorld, boolean fromBackup)",
                        "private void open(String key, Recording recording, GameWorld gameWorld)")
replay = replay.replace("            if (fromBackup) gameWorld.setPrepared();\n", "")
replay = replay.replace("        boolean varo = recording.getInfo().type() == GameType.VARO;\n", "")
replay = replay.replace("            if (varo && !fromBackup) player.sendMessage(I.prefixed(player, LangText.REPLAY_NO_BACKUP));\n", "")
replay = replace_between(replay, "    public static Component describe(Recording.Info info) {",
                         "\n    /**\n     * the player stops watching",
                         "    public static Component describe(Recording.Info info) {\n        return Component.text(info.arena());\n    }\n", "replay description")
replay = re.sub(r'^\s*if \(game instanceof VaroGame[\s\S]*?\n', "", replay, flags=re.M)
replay = re.sub(r'^\s*//.*(?:Varo|varo).*\n', "", replay, flags=re.M)
replay = replay.replace("        suspended.clear();\n", "")
if "VaroGame" in replay or "Backups" in replay or "GameType.VARO" in replay or "suspended" in replay:
    raise RuntimeError("Replay cleanup left Varo references")
write(replay_path, replay)

# Playback no longer needs a Varo calendar clock.
edit("replay/Playback.java", lambda s:
    replace_between(s, "    public String getTimeText() {", "\n    public static String formatSpeed",
                    "    public String getTimeText() {\n        return Game.formatTime(tick / 20);\n    }\n",
                    "replay time display")
)

# Admin menus now offer only Survival Games map generation and controls.
def clean_admin_menus(s):
    s = s.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
    s = s.replace("        boolean generate = type != GameType.DUELS;\n        boolean generateFirst = type == GameType.VARO || type == GameType.UHC;",
                  "        boolean generate = true;\n        boolean generateFirst = false;")
    s = re.sub(r'        if \(game instanceof VaroGame && state != GameState\.LOBBY\) \{\n[\s\S]*?        \}\n        menu\.button\(icon\(Material\.BARRIER\)', 
               "        menu.button(icon(Material.BARRIER)", s)
    s = s.replace("I.itemLines(game instanceof VaroGame ? LangText.GUI_CONTROL_STOP_VARO_LORE : LangText.GUI_CONTROL_STOP_LORE),",
                  "I.itemLines(LangText.GUI_CONTROL_STOP_LORE),")
    s = re.sub(r'            \} else if \(game instanceof VaroGame && running\) \{\n[\s\S]*?            \}\n', "            }\n", s)
    return s
edit("game/AdminMenus.java", clean_admin_menus)

edit("listeners/PlayerListener.java", lambda s:
    s.replace("        plugin.getDuels().forget(player.getUniqueId());\n", "")
)
edit("replay/ReplayMenus.java", lambda s:
    s.replace("info.type() == GameType.VARO ? Material.CLOCK : info.type().getIcon()", "info.type().getIcon()")
)

# Remove any remaining deleted-mode imports and clean source-level file names.
for base in (Path("src/main/java"), Path("src/test/java")):
    for path in base.rglob("*.java"):
        content = read(path)
        content = re.sub(r"^import .*\.(?:VaroGame|Backups|PlayHours|UhcGame|Duels|DuelsGame);\n", "", content, flags=re.M)
        write(path, content)

# The command class was renamed along with the plugin identity.
# Its source file has already been moved; make sure the public class and filename match.
cmd = main_root / "commands/CommandLayHG.java"
if not cmd.exists():
    old = main_root / "commands/CommandSurvivalGames.java"
    if old.exists():
        old.rename(cmd)

# Remove the old Java 21 compatibility test source set; LayHG targets Paper 26.3 / Java 25.
test121 = Path("src/test121")
if test121.exists():
    shutil.rmtree(test121)

# Keep the configuration English-only and remove the old game-mode root sections.
config_path = Path("src/main/resources/config.yml")
if config_path.exists():
    lines = read(config_path).splitlines()
    for key in ("varo", "uhc", "duels"):
        start = next((i for i, line in enumerate(lines) if line == key + ":"), -1)
        if start >= 0:
            end = next((i for i in range(start + 1, len(lines))
                        if re.match(r"^[A-Za-z0-9_-]+:\s*(?:#.*)?$", lines[i])), len(lines))
            del lines[start:end]
    cleaned = []
    for line in lines:
        match = re.match(r"^(\s*([A-Za-z0-9_-]+):\s*)\[(.*)\](\s*(?:#.*)?)$", line)
        if match:
            key = match.group(2).lower()
            removed = {"varo", "uhc", "duels"} | ({"varo-day", "strike"} if key == "events" else set())
            values = [value.strip() for value in match.group(3).split(",")
                      if value.strip() and value.strip().lower() not in removed]
            line = match.group(1) + ("[ " + ", ".join(values) + " ]" if values else "[]") + match.group(4)
        if re.match(r"^\s*-\s*(?:varo|uhc|duels)\s*$", line, re.I):
            continue
        if re.match(r"^\s*#.*\b(varo|uhc|duels?)\b", line, re.I):
            continue
        cleaned.append(line)
    lines = cleaned
    write(config_path, "\n".join(lines) + "\n")

# Remove unsupported mode docs and their navigation entries.
for name in ("varo.md", "uhc.md", "duels.md"):
    doc = Path("docs") / name
    if doc.exists():
        doc.unlink()
nav = Path("mkdocs.yml")
if nav.exists():
    write(nav, "\n".join(line for line in read(nav).splitlines()
                          if not re.search(r"varo|uhc|duel", line, re.I)) + "\n")

# Keep both shipped translations and filter only keys belonging to removed modes/features.
obsolete_key = lambda key: bool(re.search(
    r"varo|uhc|duel|backup|strike|strikes|time_left|info_day|command_time|game_reset|game_restore",
    key, re.I)) or key == "kick_outside_hours"
for messages_path in (Path("src/main/resources/messages.yml"), Path("src/main/resources/messages_de.yml")):
    if not messages_path.exists():
        continue
    lines = read(messages_path).replace("SurvivalGames", "LayHG").replace("Christian34", "LaynerMC").splitlines()
    cleaned = []
    skip = False
    for line in lines:
        key_match = re.match(r"^([A-Za-z0-9_-]+):", line)
        if key_match:
            skip = obsolete_key(key_match.group(1))
        if skip:
            continue
        if line.startswith("#") and re.search(r"\b(varo|uhc|duel)\b", line, re.I):
            continue
        cleaned.append(line)
    text = "\n".join(cleaned) + "\n"
    text = text.replace(", a saved Varo and its world are deleted", "")
    text = text.replace("sets the game type (survival-games, varo)", "sets the game type (survival-games)")
    text = text.replace("stops the game (Varo is saved)", "stops the game")
    write(messages_path, text)

outdated_path = Path("src/main/resources/messages-outdated.yml")
if outdated_path.exists():
    lines = read(outdated_path).splitlines()
    cleaned = []
    skip = False
    for line in lines:
        key_match = re.match(r"^([A-Za-z0-9_-]+):", line)
        if key_match:
            skip = obsolete_key(key_match.group(1))
        if not skip:
            cleaned.append(line)
    write(outdated_path, "\n".join(cleaned) + "\n")

lang_path = Path("src/main/java/net/laynermc/layhg/lib/lang/LangText.java")
if lang_path.exists():
    lines = read(lang_path).splitlines()
    cleaned = []
    for line in lines:
        key_match = re.match(r'^\s*[A-Z0-9_]+\("([^"]+)"\),?$', line)
        if key_match and obsolete_key(key_match.group(1)):
            continue
        cleaned.append(line)
    write(lang_path, "\n".join(cleaned) + "\n")

# Branding in text resources; preserve original author attribution in source and NOTICE.
for base in (Path("src/main/resources"), Path("docs"), Path(".github"), Path(".")):
    for path in base.rglob("*"):
        if not path.is_file() or path.suffix.lower() not in {".yml", ".yaml", ".md", ".kts", ".properties"}:
            continue
        if ".git" in path.parts or "build" in path.parts:
            continue
        try:
            content = read(path)
        except UnicodeDecodeError:
            continue
        content = content.replace("SurvivalGames", "LayHG")
        write(path, content)

# Disable upstream Sentry and bStats collection; the plugin has no LayHG-owned telemetry project yet.
telemetry = main_root / "Telemetry.java"
if telemetry.exists():
    content = read(telemetry).replace(
        'static final String SENTRY_DSN = "https://94c990dbad599fc5faab85f2c906f94e@o393387.ingest.us.sentry.io/4512493446103040";',
        'static final String SENTRY_DSN = "";')
    write(telemetry, content)

# Keep Apache 2.0 attribution explicit.
Path("NOTICE").write_text(
    "LayHG is a derivative work of SurvivalGames by Christian34, distributed under Apache License 2.0.\n"
    "LaynerMC maintains the LayHG modifications. See LICENSE for the license terms.\n",
    encoding="utf-8"
)

# Update telemetry tests to assert only the remaining Survival Games mode.
telemetry_test = Path("src/test/java/net/laynermc/layhg/TelemetryTest.java")
if telemetry_test.exists():
    test = read(telemetry_test)
    test = test.replace('        createArena("varo1", GameType.VARO, 4);\n', "")
    test = test.replace('assertEquals(Map.of("survival-games", 2, "varo", 1), plugin.getUsageStats().arenaTypes());',
                        'assertEquals(Map.of("survival-games", 2), plugin.getUsageStats().arenaTypes());')
    if "void theSetupOfTheServerIsDescribed()" in test:
        test = replace_between(test, "    @Test\n    void theSetupOfTheServerIsDescribed()",
                               "\n    @Test", "", "legacy telemetry setup test")
    test = test.replace("net.laynermc.layhg.game.VaroGame", "com.example.OtherPlugin")
    write(telemetry_test, test)

# Replace the old cross-mode prefix test with a Survival Games-only equivalent.
prefix_test = Path("src/test/java/net/laynermc/layhg/PrefixTest.java")
if prefix_test.exists():
    write(prefix_test, """package net.laynermc.layhg;

import net.laynermc.layhg.game.GameType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PrefixTest extends PluginTestBase {
    @Test
    void survivalGamesMessagesUseTheirConfiguredPrefix() {
        config().set("survival-games.prefix", "[SG]");
        plugin.reload();
        createGame("arena1", GameType.SURVIVAL_GAMES, 4);
        PlayerMock steve = addPlayer("Steve");
        execute(steve, "sg join arena1");
        List<String> messages = messages(steve);
        assertTrue(messages.stream().anyMatch(message -> message.startsWith("[SG] Steve has joined")),
                "survival games: " + messages);
    }

    @Test
    void anEmptyPrefixUsesThePluginPrefix() {
        config().set("survival-games.prefix", "");
        plugin.reload();
        assertEquals(LayHG.PREFIX, LayHG.prefix(GameType.SURVIVAL_GAMES));
        assertEquals(LayHG.PREFIX, LayHG.prefix(null));
    }
}
""")

# Remove the Varo-only persistence test from the shared bounty module tests.
bounty_test = Path("src/test/java/net/laynermc/layhg/modules/BountyTest.java")
if bounty_test.exists():
    test = read(bounty_test)
    test = test.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
    if "void bountiesOfAVaroAreSaved()" in test:
        test = replace_between(test, "    @Test\n    void bountiesOfAVaroAreSaved()", "\n}", "", "Varo bounty persistence test")
    write(bounty_test, test)

# Convert the shared item-restriction tests from their former Varo fixture to Survival Games.
restrictions_test = Path("src/test/java/net/laynermc/layhg/modules/RestrictionsTest.java")
if restrictions_test.exists():
    test = read(restrictions_test)
    test = test.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
    test = test.replace("Rules for items in a Varo:", "Rules for items in Survival Games:")
    test = test.replace("private VaroGame game;", "private SurvivalGame game;")
    test = re.sub(r'^\s*config\(\)\.set\("varo\.[^"]+", .*?\);\n', "", test, flags=re.M)
    test = test.replace('"varo1"', '"arena1"')
    test = test.replace('        game = (VaroGame) createGame("arena1", GameType.VARO, 3);',
                        '        config().set("survival-games.lobby-countdown", 1);\n'
                        '        config().set("survival-games.start-countdown", 1);\n'
                        '        config().set("survival-games.grace-period", 0);\n'
                        '        config().set("modules.restrictions.games", List.of("survival-games"));\n'
                        '        game = (SurvivalGame) createGame("arena1", GameType.SURVIVAL_GAMES, 3);')
    test = test.replace("// Survival Games isn't in modules.restrictions.games",
                        'config().set("modules.restrictions.games", List.of());')
    test = test.replace('SurvivalGame sg = (SurvivalGame) createGame("arena1", GameType.SURVIVAL_GAMES, 4);',
                        'SurvivalGame sg = (SurvivalGame) createGame("arena2", GameType.SURVIVAL_GAMES, 4);')
    test = test.replace('execute(alex, "sg join arena1");', 'execute(alex, "sg join arena2");')
    test = test.replace('execute(bob, "sg join arena1");', 'execute(bob, "sg join arena2");')
    write(restrictions_test, test)

# Keep the Survival Games replay tests and drop the Varo recording lifecycle tests.
replay_test = Path("src/test/java/net/laynermc/layhg/replay/ReplayTest.java")
if replay_test.exists():
    test = read(replay_test)
    test = test.replace(f"import {NEW_PACKAGE}.game.VaroGame;\n", "")
    test = test.replace("GameType.VARO", "GameType.SURVIVAL_GAMES")
    if "    // ---------------------------------------------------------------- Varo" in test:
        test = replace_between(test, "    // ---------------------------------------------------------------- Varo", "\n}", "", "Varo replay test section")
    write(replay_test, test)

# Remove any remaining tests that exercise deleted game modes, preserving shared test coverage.
legacy_test_pattern = re.compile(r"\b(?:VaroGame|UhcGame|DuelsGame|Backups|PlayHours)\b|GameType\.(?:VARO|UHC|DUELS)|getDuels\(")
for test_file in Path("src/test/java").rglob("*.java"):
    test = read(test_file)
    test = re.sub(r"^import .*\.(?:VaroGame|Backups|PlayHours|UhcGame|Duels|DuelsGame);\n", "", test, flags=re.M)
    cursor = 0
    while True:
        annotation = re.search(r"(?m)^[ \t]*@(?:Test|ParameterizedTest|RepeatedTest)\b", test[cursor:])
        if annotation is None:
            break
        start = cursor + annotation.start()
        opening = test.find("{", cursor + annotation.end())
        if opening < 0:
            break
        depth = 0
        end = -1
        for index in range(opening, len(test)):
            if test[index] == "{":
                depth += 1
            elif test[index] == "}":
                depth -= 1
                if depth == 0:
                    end = index + 1
                    break
        if end < 0:
            break
        block = test[start:end]
        if legacy_test_pattern.search(block):
            test = test[:start] + test[end:]
            cursor = start
        else:
            cursor = end
    write(test_file, test)

# Remove test classes dedicated to deleted standalone systems.
for test_file in Path("src/test/java").rglob("*Test.java"):
    if re.search(r"Varo|Uhc|Duels|PlayHours|Backups", test_file.stem, re.I):
        test_file.unlink()

# Verify the removed implementations are no longer present or referenced.
for path in (Path("src/main/java"), Path("src/test/java")):
    for file in path.rglob("*.java"):
        content = read(file)
        if re.search(r"GameType\.(?:VARO|UHC|DUELS)|VaroGame|UhcGame|DuelsGame|Backups|PlayHours|getDuels\(", content):
            raise RuntimeError(f"Legacy mode reference remains in {file}")

print("LayHG source namespace and Survival Games-only cleanup completed.")
