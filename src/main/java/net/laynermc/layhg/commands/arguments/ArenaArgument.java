package net.laynermc.layhg.commands.arguments;

import net.laynermc.layhg.LayHG;
import net.laynermc.layhg.arena.Arena;
import net.laynermc.layhg.lib.lang.LangText;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.context.CommandInput;
import org.incendo.cloud.parser.ArgumentParseResult;
import org.incendo.cloud.parser.ArgumentParser;
import org.incendo.cloud.suggestion.BlockingSuggestionProvider;
import org.jetbrains.annotations.NotNull;

/**
 * Command argument for an arena of arenas.yml (by name, any case), suggests all arena names.
 *
 * @author Christian34
 */
public final class ArenaArgument {

    private ArenaArgument() {
    }

    public static final class ArenaParser<C> implements ArgumentParser<C, Arena>, BlockingSuggestionProvider.Strings<C> {

        @Override
        public @NotNull ArgumentParseResult<Arena> parse(@NotNull CommandContext<C> commandContext, @NotNull CommandInput commandInput) {
            final String input = commandInput.peekString();
            Arena arena = LayHG.getInstance().getArenaManager().get(input);
            if (arena == null) {
                return ArgumentParseResult.failure(new MessageException(LangText.ARENA_NOT_FOUND, input));
            }
            commandInput.readString();
            return ArgumentParseResult.success(arena);
        }

        @Override
        public @NotNull Iterable<String> stringSuggestions(@NotNull CommandContext<C> commandContext, @NotNull CommandInput input) {
            return LayHG.getInstance().getArenaManager().getArenas().stream().map(Arena::getName).toList();
        }

    }

}
