package me.mykindos.betterpvp.progression.profession.woodcutting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.treefellercooldown.TreeFellerCooldownAttribute;
import me.mykindos.betterpvp.progression.profession.woodcutting.commands.TreeCompactorCommand;
import me.mykindos.betterpvp.progression.profession.woodcutting.commands.WoodcuttingCommand;
import me.mykindos.betterpvp.progression.profession.woodcutting.commands.WoodcuttingExperienceCommand;
import me.mykindos.betterpvp.progression.profession.woodcutting.item.CompactedLog;
import me.mykindos.betterpvp.progression.profession.woodcutting.item.TreeBark;
import me.mykindos.betterpvp.progression.profession.woodcutting.item.WillwoodAxe;
import me.mykindos.betterpvp.progression.profession.woodcutting.leaderboards.TotalLogsChoppedLeaderboard;
import me.mykindos.betterpvp.progression.profession.woodcutting.listener.PropaguleListener;
import me.mykindos.betterpvp.progression.profession.woodcutting.listener.SaplingGrowListener;
import me.mykindos.betterpvp.progression.profession.woodcutting.listener.WoodcuttingListener;
import me.mykindos.betterpvp.progression.profession.woodcutting.listener.WoodcuttingLogDropLootListener;
import me.mykindos.betterpvp.progression.profession.woodcutting.repository.WoodcuttingRepository;
import me.mykindos.betterpvp.progression.tips.tips.WoodcuttingExperienceTip;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Woodcutting: logs, saplings, woodcutting items, its commands and leaderboard.
 */
public final class WoodcuttingFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<Reloadable> reloadables;
    private final FeatureContent content;
    private final TreeFellerInteraction treeFeller;
    private final TreeFellerCooldownAttribute treeFellerCooldown;
    private final WoodcuttingRepository woodcuttingRepository;

    @Inject
    WoodcuttingFeature(PropaguleListener propaguleListener, SaplingGrowListener saplingGrowListener,
                       WoodcuttingListener woodcuttingListener,
                       WoodcuttingLogDropLootListener woodcuttingLogDropLootListener,
                       TreeCompactorCommand treeCompactorCommand, WoodcuttingCommand woodcuttingCommand,
                       WoodcuttingExperienceCommand woodcuttingExperienceCommand,
                       TotalLogsChoppedLeaderboard totalLogsChoppedLeaderboard, CompactedLog compactedLog,
                       TreeBark treeBark, WillwoodAxe willwoodAxe, WoodcuttingExperienceTip woodcuttingExperienceTip,
                       WoodcuttingHandler woodcuttingHandler, TreeFellerInteraction treeFeller,
                       TreeFellerCooldownAttribute treeFellerCooldown, WoodcuttingRepository woodcuttingRepository) {
        this.listeners = List.of(propaguleListener, saplingGrowListener, woodcuttingListener,
                woodcuttingLogDropLootListener);
        this.commands = List.of(treeCompactorCommand, woodcuttingCommand, woodcuttingExperienceCommand);
        this.reloadables = List.of(woodcuttingHandler);
        this.content = FeatureContent.builder()
                .items(compactedLog, treeBark, willwoodAxe)
                .leaderboards(totalLogsChoppedLeaderboard)
                .tips(woodcuttingExperienceTip)
                .build();
        this.treeFeller = treeFeller;
        this.treeFellerCooldown = treeFellerCooldown;
        this.woodcuttingRepository = woodcuttingRepository;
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
        return reloadables;
    }

    @Override
    public FeatureContent content() {
        return content;
    }

    @Override
    public void enable() {
        treeFeller.setModifier(treeFellerCooldown);
    }

    @Override
    public void disable() {
        woodcuttingRepository.processQueuedChoppedLogs(false);
    }

}
