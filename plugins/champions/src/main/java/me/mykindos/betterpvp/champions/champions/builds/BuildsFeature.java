package me.mykindos.betterpvp.champions.champions.builds;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.builds.listeners.BuildListener;
import me.mykindos.betterpvp.champions.champions.commands.BuildCommand;
import me.mykindos.betterpvp.champions.champions.commands.SendSkillsCommand;
import me.mykindos.betterpvp.champions.champions.commands.SkillDescription;
import me.mykindos.betterpvp.champions.champions.commands.SkillsCommand;
import me.mykindos.betterpvp.champions.item.BuildSelector;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Builds: editing and applying skill builds, the build selector item and the build and skill commands.
 */
public final class BuildsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<BaseItem> items;
    private final BuildManager buildManager;

    @Inject
    BuildsFeature(BuildManager buildManager,
            BuildListener buildListener,
            BuildCommand buildCommand,
            SkillsCommand skillsCommand,
            SendSkillsCommand sendSkillsCommand,
            SkillDescription skillDescription,
            BuildSelector buildSelector) {
        this.listeners = List.of(buildListener);
        this.commands = List.of(buildCommand, skillsCommand, sendSkillsCommand, skillDescription);
        this.items = List.of(buildSelector);
        this.buildManager = buildManager;
    }

    @Override
    public void disable() {
        buildManager.flushSaves();
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return items.stream().filter(Reloadable.class::isInstance).map(Reloadable.class::cast).toList();
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .items(items.toArray(BaseItem[]::new))
                .build();
    }

}
