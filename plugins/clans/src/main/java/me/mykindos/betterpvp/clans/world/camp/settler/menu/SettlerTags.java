package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/** The tag glyphs menus show in place of a settler's rarity. */
public final class SettlerTags {

    private static final Map<SettlerRarity, String> RARITIES = Map.of(
            SettlerRarity.COMMON, "\uE00B",
            SettlerRarity.UNCOMMON, "\uE03B",
            SettlerRarity.RARE, "\uE02F",
            SettlerRarity.LEGENDARY, "\uE01E");

    private SettlerTags() {
    }

    public static @NotNull Component rarity(@NotNull SettlerRarity rarity) {
        return glyph(RARITIES.get(rarity));
    }

    private static @NotNull Component glyph(@NotNull String glyph) {
        return Component.text(glyph, NamedTextColor.WHITE)
                .font(Key.key("betterpvp", "tags"))
                .shadowColor(ShadowColor.none());
    }
}
