package me.mykindos.betterpvp.core.framework.startup;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeRegistry;
import org.bukkit.NamespacedKey;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The summary the bot test checks: one line per enabled BetterPvP plugin, in name order, then the registries. */
class StartupSummaryTest {

    @Test
    void eachEnabledPluginThenItemsAndEachRecipeRegistry() {
        final ItemRegistry items = mock(ItemRegistry.class);
        when(items.getItems()).thenReturn(Map.of(new NamespacedKey("core", "a"), mock(BaseItem.class),
                new NamespacedKey("core", "b"), mock(BaseItem.class)));
        final RecipeRegistries recipes = mock(RecipeRegistries.class);
        final RecipeRegistry<?> smelting = registry(1);
        final RecipeRegistry<?> crafting = registry(3);
        doReturn(Map.of(new NamespacedKey("betterpvp", "smelting"), smelting,
                new NamespacedKey("betterpvp", "crafting"), crafting)).when(recipes).getRegistries();
        final Plugin vanilla = mock(Plugin.class);
        when(vanilla.isEnabled()).thenReturn(true);

        final List<String> lines = new StartupSummary(mock(Core.class), items, recipes).lines(new Plugin[]{
                plugin("Shops", true, 4, 2, 1), vanilla, plugin("Clans", true, 30, 12, 9), plugin("Broken", false, 0, 0, 0)});

        assertEquals(List.of(
                "Startup summary: plugin=Clans features=30 listeners=12 commands=9",
                "Startup summary: plugin=Shops features=4 listeners=2 commands=1",
                "Startup summary: items=2 recipes.crafting=3 recipes.smelting=1"), lines);
    }

    private static RecipeRegistry<?> registry(int recipes) {
        final RecipeRegistry<?> registry = mock(RecipeRegistry.class);
        doReturn(new ArrayList<>(Collections.nCopies(recipes, new Object()))).when(registry).getRecipes();
        return registry;
    }

    private static BPvPPlugin plugin(String name, boolean enabled, int features, int listeners, int commands) {
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        when(plugin.getName()).thenReturn(name);
        when(plugin.isEnabled()).thenReturn(enabled);
        when(plugin.getEnabledFeatures()).thenReturn(features);
        final ArrayList<Listener> registered = new ArrayList<>();
        for (int i = 0; i < listeners; i++) {
            registered.add(mock(Listener.class));
        }
        when(plugin.getListeners()).thenReturn(registered);
        when(plugin.getRegisteredCommands()).thenReturn(commands);
        return plugin;
    }
}
