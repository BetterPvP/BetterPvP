package me.mykindos.betterpvp.core.item.config;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An item's settings: each lives at {@code <key>.<name>} in the item's config file, and a missing one is written with
 * its default.
 */
class ConfigTest {

    private final ExtendedYamlConfiguration weapons = new ExtendedYamlConfiguration();
    private final BPvPPlugin plugin = mock(BPvPPlugin.class);

    ConfigTest() {
        when(plugin.getConfig("items/weapon")).thenReturn(weapons);
        when(plugin.getConfig("custom")).thenReturn(weapons);
    }

    @Test
    @DisplayName("An item's settings are in items/<group>.yml under its key, without the namespace")
    void anItemsSettingsAreUnderItsKey() {
        final Config config = Config.item(plugin, item(Blade.class));

        assertEquals(12.0, config.getConfig("damage", 12.0, Double.class));
        weapons.set("blade.damage", 15.0);

        assertEquals(15.0, config.getConfig("damage", 12.0, Double.class));
    }

    @Test
    @DisplayName("A fork puts its section in front of every name, and forks nest")
    void forksPrefixTheirSection() {
        final Config dash = Config.item(plugin, item(Blade.class)).fork("dash");
        final Config cooldown = dash.fork("cooldown");

        dash.getConfig("range", 4, Integer.class);
        cooldown.getConfig("seconds", 2, Integer.class);

        assertEquals(4, weapons.getInt("blade.dash.range"));
        assertEquals(2, weapons.getInt("blade.dash.cooldown.seconds"));
    }

    @Test
    @DisplayName("An item's settings can live in another file")
    void anItemCanUseAnotherFile() {
        Config.item(plugin, "custom", item(Blade.class)).getConfig("speed", 3, Integer.class);

        assertEquals(3, weapons.getInt("blade.speed"));
    }

    @Test
    @DisplayName("getConfigObject saves a missing default too, the same as getConfig")
    void getConfigObjectAlsoSaves() {
        Config.of(plugin, "items/weapon", "axe").getConfigObject("reach", 3.0, Double.class);

        assertEquals(3.0, weapons.getDouble("axe.reach"));
    }

    @Test
    @DisplayName("An item class without @ItemKey has no config")
    void anItemWithoutAKeyFails() {
        assertThrows(NullPointerException.class, () -> Config.item(plugin, item(Unkeyed.class)));
    }

    private static BaseItem item(Class<? extends BaseItem> type) {
        final BaseItem item = mock(type);
        when(item.getItemGroup()).thenReturn(ItemGroup.WEAPON);
        return item;
    }

    @ItemKey("core:blade")
    abstract static class Blade extends BaseItem {
        Blade() {
            super("Blade", null, ItemGroup.WEAPON, null);
        }
    }

    abstract static class Unkeyed extends BaseItem {
        Unkeyed() {
            super("Unkeyed", null, ItemGroup.WEAPON, null);
        }
    }
}
