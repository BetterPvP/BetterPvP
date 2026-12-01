package me.mykindos.betterpvp.core.framework.startup;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Logs what each BetterPvP plugin registered once the server has finished starting, one {@code Startup summary:}
 * line per plugin and one for the shared registries. The bot test compares these lines with a checked-in baseline,
 * so a plugin that loses features, listeners, commands, items or recipes fails CI.
 */
@Singleton
public final class StartupSummary implements Listener {

    static final String PREFIX = "Startup summary:";

    private final Core core;
    private final ItemRegistry items;
    private final RecipeRegistries recipes;

    @Inject
    StartupSummary(Core core, ItemRegistry items, RecipeRegistries recipes) {
        this.core = core;
        this.items = items;
        this.recipes = recipes;
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP) {
            return;
        }
        lines(Bukkit.getPluginManager().getPlugins()).forEach(core.getLogger()::info);
    }

    /** The summary, plugins in name order, then items and each recipe registry. */
    @NotNull List<String> lines(@NotNull Plugin[] plugins) {
        final List<String> lines = new ArrayList<>();
        final Map<String, BPvPPlugin> ours = new TreeMap<>();
        for (Plugin plugin : plugins) {
            if (plugin instanceof BPvPPlugin bpvp && plugin.isEnabled()) {
                ours.put(plugin.getName(), bpvp);
            }
        }
        ours.forEach((name, plugin) -> lines.add(PREFIX + " plugin=" + name
                + " features=" + plugin.getEnabledFeatures()
                + " listeners=" + plugin.getListeners().size()
                + " commands=" + plugin.getRegisteredCommands()));

        final StringBuilder shared = new StringBuilder(PREFIX).append(" items=").append(items.getItems().size());
        new TreeMap<>(recipes.getRegistries()).forEach((key, registry) ->
                shared.append(" recipes.").append(key.getKey()).append('=').append(registry.getRecipes().size()));
        lines.add(shared.toString());
        return lines;
    }
}
