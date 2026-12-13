package me.mykindos.betterpvp.core.framework.feature;

import jakarta.inject.Provider;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.block.SmartBlockRegistry;
import me.mykindos.betterpvp.core.client.achievements.loader.AchievementLoader;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.adapter.Adapters;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.BaseItem;
import org.bukkit.Bukkit;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds and registers the features of one plugin that belong on this server. A feature that is skipped is
 * never constructed, so none of its objects exist here.
 */
@CustomLog
public final class FeatureRegistry {

    private final BPvPPlugin plugin;
    private final CommandLoader commandLoader;
    private final CoreServices services;
    private final Adapters adapters;
    private final List<Feature> enabled = new ArrayList<>();

    public FeatureRegistry(BPvPPlugin plugin, CommandLoader commandLoader, CoreServices services) {
        this.plugin = plugin;
        this.commandLoader = commandLoader;
        this.services = services;
        this.adapters = new Adapters(plugin);
    }

    public void enable(Map<Class<?>, Provider<Feature>> features) {
        final List<Feature> built = new ArrayList<>();
        for (Map.Entry<Class<?>, Provider<Feature>> entry : features.entrySet()) {
            final Class<?> type = entry.getKey();
            if (!adapters.canLoad(type)) {
                log.info("Skipped feature {} on this server", type.getSimpleName()).submit();
                continue;
            }
            built.add(entry.getValue().get());
        }

        // Content first, so a feature's listeners and enable() can find what another feature added
        registerContent(built);

        final UpdateEventExecutor updateEventExecutor = services.updateEventExecutor();
        for (Feature feature : built) {
            feature.listeners().forEach(listener -> {
                registerEvents(listener);
                updateEventExecutor.register(listener);
            });
            feature.tickers().forEach(updateEventExecutor::register);
            feature.commands().forEach(commandLoader::load);
            feature.reloadables().forEach(reloadable -> {
                reloadable.reload();
                plugin.getReloadables().add(reloadable);
            });
            feature.enable();
            enabled.add(feature);
        }
        updateEventExecutor.sort();
        plugin.recordEnabledFeatures(enabled.size());
        log.info("Enabled {} of {} features for {}", enabled.size(), features.size(), plugin.getName()).submit();
    }

    public void disable() {
        enabled.forEach(Feature::disable);
        enabled.clear();
    }

    /** A listener two features share is registered with Bukkit once, so its handlers don't run twice. */
    private void registerEvents(Listener listener) {
        if (!plugin.getListeners().contains(listener)) {
            plugin.getListeners().add(listener);
            Bukkit.getPluginManager().registerEvents(listener, plugin);
        }
    }

    private void registerContent(List<Feature> features) {
        final List<BaseItem> items = new ArrayList<>();
        final List<SmartBlock> smartBlocks = new ArrayList<>();
        final AchievementLoader achievements = new AchievementLoader(plugin, services.achievementManager());
        boolean readsAchievementSettings = false;

        for (Feature feature : features) {
            final FeatureContent content = feature.content();
            items.addAll(content.getItems());
            content.getLeaderboards()
                    .forEach(board -> services.leaderboardManager().addObject(board.getName(), board));
            content.getTips().forEach(tip -> services.tipManager().registerTip(plugin, tip));
            content.getAchievementCategories().forEach(achievements::loadCategory);
            content.getAchievements().forEach(achievements::load);
            content.getAchievementLoaders().forEach(achievements::loadLoader);
            smartBlocks.addAll(content.getSmartBlocks());
            readsAchievementSettings |= !content.getAchievements().isEmpty() || !content.getAchievementLoaders().isEmpty();
        }

        if (!items.isEmpty()) {
            services.itemLoader().load(plugin, items);
        }
        if (!smartBlocks.isEmpty()) {
            final SmartBlockRegistry blockRegistry = services.smartBlockRegistry();
            smartBlocks.forEach(blockRegistry::registerBlock);
        }
        // Achievements write their missing defaults into achievements.yml
        if (readsAchievementSettings) {
            plugin.saveConfig();
        }
    }

}
