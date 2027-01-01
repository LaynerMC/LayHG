package net.laynermc.layhg.commands;

import net.laynermc.layhg.FakeForms;
import net.laynermc.layhg.PluginTestBase;
import net.laynermc.layhg.game.GameType;
import net.laynermc.layhg.integrations.BedrockForms;
import net.laynermc.layhg.lib.Menu;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandSettingsTest extends PluginTestBase {
    private PlayerMock admin;

    @BeforeEach
    void setUpAdmin() {
        admin = addAdmin("Admin");
    }

    private YamlConfiguration saved() {
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "config.yml"));
    }

    @Test
    void numbersAreChangedAndSaved() {
        execute(admin, "sg settings survival-games grace-period 2");
        assertContains(messages(admin), "grace-period is 2 now. All settings: /sg settings survival-games");
        assertEquals(2, config().getInt("survival-games.grace-period"));
        assertEquals(2, saved().getInt("survival-games.grace-period"));

        execute(admin, "sg settings survival-games world-border.size 300");
        assertEquals(300, config().getInt("survival-games.world-border.size"), "settings of sections");
        execute(admin, "sg settings survival-games world-border.damage 0,5");
        assertEquals(0.5, config().getDouble("survival-games.world-border.damage"), "a comma works too");
    }

    @Test
    void switchesAreChanged() {
        assertFalse(config().getBoolean("survival-games.friendly-fire"));
        execute(admin, "sg settings survival-games friendly-fire on");
        assertTrue(config().getBoolean("survival-games.friendly-fire"));
        assertTrue(saved().getBoolean("survival-games.friendly-fire"));
        execute(admin, "sg settings survival-games friendly-fire false");
        assertFalse(config().getBoolean("survival-games.friendly-fire"));
    }

    @Test
    void invalidInput() {
        execute(admin, "sg settings survival-games grace-period abc");
        assertContains(messages(admin), "abc isn't a valid value for grace-period.");
        execute(admin, "sg settings survival-games grace-period 2.5");
        assertContains(messages(admin), "2.5 isn't a valid value for grace-period.");
        execute(admin, "sg settings survival-games friendly-fire maybe");
        assertContains(messages(admin), "maybe isn't a valid value for friendly-fire.");
        execute(admin, "sg settings survival-games nope 1");
        assertContains(messages(admin), "There is no setting nope.");
        execute(admin, "sg settings skywars");
        assertContains(messages(admin), "Unknown game type skywars");
        assertEquals(60, config().getInt("survival-games.grace-period"));
    }

    @Test
    void onlyAdmins() {
        PlayerMock steve = addPlayer("Steve");
        int before = config().getInt("survival-games.grace-period");
        execute(steve, "sg settings survival-games grace-period 600");
        assertContains(messages(steve), "You do not have permission");
        assertEquals(before, config().getInt("survival-games.grace-period"));
    }

    @Test
    void theConsoleNeedsAValue() {
        var console = server.getConsoleSender();
        execute(console, "sg settings survival-games");
        assertContains(messages(console), "Only players can execute this command!");
        execute(console, "sg settings survival-games grace-period 20");
        assertEquals(20, config().getInt("survival-games.grace-period"));
    }

    @Test
    void settingsMenu() {
        FakeForms forms = new FakeForms();
        plugin.setBedrockForms(forms);
        execute(admin, "sg settings");
        assertEquals(List.of("Survival Games", "Back"), forms.buttons());

        forms.click(admin, "Survival Games");
        assertEquals("Settings: Survival Games", FakeForms.plain(forms.last().getTitle()));
        List<String> settings = forms.buttons();
        assertTrue(settings.containsAll(List.of("grace-period", "friendly-fire", "world-border.size")), settings.toString());
        assertFalse(settings.contains("world-border"), "no sections");
        assertContains(forms.lore("friendly-fire"), "Value: false");
        assertContains(forms.lore("friendly-fire"), "Click to switch");

        forms.click(admin, "friendly-fire");
        assertTrue(config().getBoolean("survival-games.friendly-fire"));
        assertContains(forms.lore("friendly-fire"), "Value: true");

        forms.click(admin, "grace-period");
        BedrockForms.Question question = forms.questions.getLast();
        assertEquals("grace-period", FakeForms.plain(question.title()));
        question.action().accept(admin, new BedrockForms.Answer("20", -1));
        assertEquals(20, config().getInt("survival-games.grace-period"));
        assertContains(forms.lore("grace-period"), "Value: 20");
    }

    @Test
    void javaPlayersGetTheCommandForNumbers() {
        List<Menu> menus = new ArrayList<>();
        plugin.setBedrockForms((player, menu) -> menus.add(menu));
        execute(admin, "sg settings survival-games");
        messages(admin);
        menus.getLast().getButtons().stream().filter(button -> FakeForms.plain(button.name()).equals("grace-period"))
                .findFirst().orElseThrow().action().accept(admin);
        assertContains(messages(admin), "Type the new value of grace-period: /sg settings survival-games grace-period <value>");

        execute(admin, "sg settings survival-games grace-period");
        assertContains(messages(admin), "Type the new value of grace-period");
        assertNotContains(messages(admin), "Several entries");
    }

    @Test
    void settingsAreSuggested() {
        assertTrue(CommandSettings.getSettings(GameType.SURVIVAL_GAMES)
                .containsAll(List.of("grace-period", "map-voting.enabled", "reveal.minutes", "deathmatch.players")));
    }
}
