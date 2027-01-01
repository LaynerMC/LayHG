package net.laynermc.layhg.game;
import net.laynermc.layhg.lib.lang.LangText;
import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Locale;
/** The only game mode supported by LayHG. @author Christian34 (original work); modifications by LaynerMC */
public enum GameType {
    SURVIVAL_GAMES("survival-games", LangText.TYPE_SURVIVAL_GAMES);
    private final String key;
    private final LangText displayName;
    GameType(String key, LangText displayName) { this.key = key; this.displayName = displayName; }
    public String getKey() { return key; }
    public LangText getDisplayName() { return displayName; }
    public Material getIcon() { return Material.IRON_SWORD; }
    @Nullable public static GameType parse(@Nullable String name) {
        if (name == null) return null;
        String key = name.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        return key.equals("sg") || key.equals("survivalgames") || key.equals("survival-games") ? SURVIVAL_GAMES : null;
    }
    public static List<String> keys() { return List.of(SURVIVAL_GAMES.getKey()); }
}
