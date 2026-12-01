package me.mykindos.betterpvp.core.framework.feature;

import jakarta.inject.Provider;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.block.SmartBlockRegistry;
import me.mykindos.betterpvp.core.client.achievements.loader.AchievementLoader;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.adapter.Adapters;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemLoader;
import me.mykindos.betterpvp.core.listener.loader.ListenerLoader;
import me.mykindos.betterpvp.core.stats.loader.LeaderboardLoader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private final Set<Class<?>> registered = new HashSet<>();

    public FeatureRegistry(BPvPPlugin plugin, CommandLoader commandLoader, CoreServices services) {
        this.plugin = plugin;
        this.commandLoader = commandLoader;
        this.services = services;
        this.adapters = new Adapters(plugin);
    }

    public void enable(Map<Class<?>, Provider<Feature>> features) {
        final RoleGate gate = RoleGate.current();
        final List<Feature> built = new ArrayList<>();
        for (Map.Entry<Class<?>, Provider<Feature>> entry : features.entrySet()) {
            final Class<?> type = entry.getKey();
            if (!gate.allows(type) || !adapters.hasDependencies(type)) {
                log.info("Skipped feature {} on this server", type.getSimpleName()).submit();
                continue;
            }
            built.add(entry.getValue().get());
        }

        // Content first, so a feature's listeners and enable() can find what another feature added
        registerContent(built);
        built.forEach(this::record);

        final UpdateEventExecutor updateEventExecutor = services.updateEventExecutor();
        for (Feature feature : built) {
            feature.listeners().forEach(listener -> {
                ListenerLoader.register(plugin, listener);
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

    /**
     * Every class the enabled features registered: their listeners, tickers, commands and sub-commands, reload hooks
     * and content. A plugin that also scans its classpath skips these.
     */
    public Set<Class<?>> registeredTypes() {
        return Collections.unmodifiableSet(registered);
    }

    public void disable() {
        enabled.forEach(Feature::disable);
        enabled.clear();
    }

    private void record(Feature feature) {
        feature.listeners().forEach(listener -> registered.add(listener.getClass()));
        feature.tickers().forEach(ticker -> registered.add(ticker.getClass()));
        feature.commands().forEach(this::recordCommand);
        feature.reloadables().forEach(reloadable -> registered.add(reloadable.getClass()));
        final FeatureContent content = feature.content();
        content.getItems().forEach(item -> registered.add(item.getClass()));
        content.getLeaderboards().forEach(leaderboard -> registered.add(leaderboard.getClass()));
        content.getTips().forEach(tip -> registered.add(tip.getClass()));
        content.getAchievementCategories().forEach(category -> registered.add(category.getClass()));
        content.getAchievements().forEach(achievement -> registered.add(achievement.getClass()));
        content.getAchievementLoaders().forEach(loader -> registered.add(loader.getClass()));
        content.getSmartBlocks().forEach(block -> registered.add(block.getClass()));
    }

    private void recordCommand(ICommand command) {
        registered.add(command.getClass());
        command.getSubCommands().forEach(this::recordCommand);
    }

    private void registerContent(List<Feature> features) {
        final List<BaseItem> items = new ArrayList<>();
        final List<SmartBlock> smartBlocks = new ArrayList<>();
        final LeaderboardLoader leaderboards = new LeaderboardLoader(services.leaderboardManager(), plugin);
        final AchievementLoader achievements = new AchievementLoader(plugin, services.achievementManager());
        boolean readsAchievementSettings = false;

        for (Feature feature : features) {
            final FeatureContent content = feature.content();
            items.addAll(content.getItems());
            content.getLeaderboards().forEach(leaderboards::register);
            content.getTips().forEach(tip -> services.tipManager().registerTip(plugin, tip));
            content.getAchievementCategories().forEach(achievements::loadCategory);
            content.getAchievements().forEach(achievements::load);
            content.getAchievementLoaders().forEach(achievements::loadLoader);
            smartBlocks.addAll(content.getSmartBlocks());
            readsAchievementSettings |= !content.getAchievements().isEmpty() || !content.getAchievementLoaders().isEmpty();
        }

        if (!items.isEmpty()) {
            new ItemLoader(plugin).load(items);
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
