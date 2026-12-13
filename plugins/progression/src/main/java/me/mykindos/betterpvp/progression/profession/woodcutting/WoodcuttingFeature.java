package me.mykindos.betterpvp.progression.profession.woodcutting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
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

/**
 * Woodcutting: logs, saplings, woodcutting items, its commands and leaderboard.
 */
public final class WoodcuttingFeature extends BaseFeature {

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
        listen(propaguleListener, saplingGrowListener, woodcuttingListener, woodcuttingLogDropLootListener);
        command(treeCompactorCommand, woodcuttingCommand, woodcuttingExperienceCommand);
        reload(woodcuttingHandler);
        provide().items(compactedLog, treeBark, willwoodAxe)
                .leaderboards(totalLogsChoppedLeaderboard)
                .tips(woodcuttingExperienceTip);
        this.treeFeller = treeFeller;
        this.treeFellerCooldown = treeFellerCooldown;
        this.woodcuttingRepository = woodcuttingRepository;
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
