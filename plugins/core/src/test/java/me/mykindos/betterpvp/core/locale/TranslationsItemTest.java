package me.mykindos.betterpvp.core.locale;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Items are translated per viewer as they are sent: a copy gets its name and lore resolved into the viewer's language,
 * and an item with nothing to translate is passed through untouched.
 */
@DisplayName("Translating items")
class TranslationsItemTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    @BeforeAll
    static void registerBundle() {
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(TranslationsItemTest.class.getClassLoader(), "translations.core");
    }

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an item's translated name and lore are resolved on a copy, leaving the original as it was")
    void rendersACopy() {
        final ItemStack item = new ItemStack(Material.STONE);
        item.setData(DataComponentTypes.ITEM_NAME, Translations.component("core.item.stone.name"));
        item.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(Translations.component("core.item.stone.name"),
                Component.text("plain"))));

        final ItemStack rendered = Translations.renderItemStack(item, Locale.ENGLISH);

        assertNotSame(item, rendered);
        assertEquals("Stone", PLAIN.serialize(rendered.getData(DataComponentTypes.ITEM_NAME)));
        assertEquals(List.of("Stone", "plain"), rendered.getData(DataComponentTypes.LORE).lines().stream()
                .map(PLAIN::serialize).toList());
        assertEquals(Translations.component("core.item.stone.name"), item.getData(DataComponentTypes.ITEM_NAME));
    }

    @Test
    @DisplayName("a custom name is translated too")
    void customName() {
        final ItemStack item = new ItemStack(Material.STONE);
        item.setData(DataComponentTypes.CUSTOM_NAME, Translations.component("core.item.stone.name"));

        final ItemStack rendered = Translations.renderItemStack(item, null);

        assertEquals("Stone", PLAIN.serialize(rendered.getData(DataComponentTypes.CUSTOM_NAME)));
    }

    @Test
    @DisplayName("an item with nothing to translate, an empty slot and no item at all are passed through as they are")
    void passesThrough() {
        final ItemStack plain = new ItemStack(Material.STONE);
        plain.setData(DataComponentTypes.ITEM_NAME, Component.text("Just stone"));
        plain.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(Component.text("plain"))));
        final ItemStack air = new ItemStack(Material.AIR);

        assertSame(plain, Translations.renderItemStack(plain, Locale.ENGLISH));
        assertSame(air, Translations.renderItemStack(air, Locale.ENGLISH));
        assertNull(Translations.renderItemStack(null, Locale.ENGLISH));
    }

    @Test
    @DisplayName("lore lines come unstyled when asked raw, grey and upright otherwise, and a missing key gives none")
    void lines() {
        final Component[] styled = Translations.componentLines("core.item.smelter.lore");
        final Component[] raw = Translations.rawComponentLines("core.item.smelter.lore");

        assertEquals(styled.length, raw.length);
        assertEquals(NamedTextColor.GRAY, styled[0].color());
        assertEquals(TextDecoration.State.FALSE, styled[0].decoration(TextDecoration.ITALIC));
        assertNull(raw[0].color());
        assertEquals(0, Translations.rawComponentLines("core.nothing.here").length);
        assertEquals(0, Translations.componentLines("core.nothing.here").length);
    }

    @Test
    @DisplayName("only a key some bundle has counts as a translation")
    void hasTranslation() {
        assertTrue(Translations.hasTranslation("core.item.stone.name"));
        assertFalse(Translations.hasTranslation("core.nothing.here"));
        assertFalse(Translations.hasTranslation(""));
        assertFalse(Translations.hasTranslation(null));
    }
}
