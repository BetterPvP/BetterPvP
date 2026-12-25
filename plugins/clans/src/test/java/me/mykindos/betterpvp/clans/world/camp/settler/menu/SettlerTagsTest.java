package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SettlerTagsTest {

    @Test
    void ac24_raritiesShowAsTheirTagGlyphs() {
        final Map<SettlerRarity, String> glyphs = Map.of(
                SettlerRarity.COMMON, "",
                SettlerRarity.UNCOMMON, "",
                SettlerRarity.RARE, "",
                SettlerRarity.LEGENDARY, "");
        glyphs.forEach((rarity, glyph) -> assertTag(SettlerTags.rarity(rarity), glyph));
    }

    private static void assertTag(Component tag, String glyph) {
        assertEquals(glyph, ((TextComponent) tag).content());
        assertEquals(NamedTextColor.WHITE, tag.color());
        assertEquals(Key.key("betterpvp", "tags"), tag.font());
        assertEquals(ShadowColor.none(), tag.shadowColor());
    }
}
