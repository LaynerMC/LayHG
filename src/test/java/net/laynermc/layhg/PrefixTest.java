package net.laynermc.layhg;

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
