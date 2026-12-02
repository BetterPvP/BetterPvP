package me.mykindos.betterpvp.progression;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.progression.commands.ProgressionCommand;
import me.mykindos.betterpvp.progression.commands.StatsCommand;
import me.mykindos.betterpvp.progression.listener.ProgressionListener;
import me.mykindos.betterpvp.progression.profession.leaderboards.ProfessionLevelLeaderboard;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.SkillTreeAccessProvider;
import me.mykindos.betterpvp.progression.profession.skill.fishing.expertbaiter.ExpertBaiterAccessProvider;
import me.mykindos.betterpvp.progression.profile.listener.ProfessionProfileListener;
import me.mykindos.betterpvp.progression.profile.repository.ProfessionProfileRepository;
import me.mykindos.betterpvp.progression.quest.QuestProgressionBridge;
import me.mykindos.betterpvp.progression.settings.ProfessionSettingsListener;
import me.mykindos.betterpvp.progression.tips.ProgressionTipListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Profession profiles, the skill tree and the {@code /progression} and {@code /stats} commands.
 */
public final class ProgressionFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final FeatureContent content;
    private final ProfessionNodeManager nodeManager;
    private final ItemAccessService itemAccessService;
    private final SkillTreeAccessProvider skillTreeAccess;
    private final ExpertBaiterAccessProvider expertBaiterAccess;
    private final ProfessionProfileRepository profileRepository;

    @Inject
    ProgressionFeature(ProgressionListener progressionListener, ProfessionProfileListener professionProfileListener,
                       ProfessionSettingsListener professionSettingsListener,
                       QuestProgressionBridge questProgressionBridge, ProgressionTipListener progressionTipListener,
                       ProgressionCommand progressionCommand, StatsCommand statsCommand,
                       ProfessionLevelLeaderboard professionLevelLeaderboard, ProfessionNodeManager nodeManager,
                       ItemAccessService itemAccessService, SkillTreeAccessProvider skillTreeAccess,
                       ExpertBaiterAccessProvider expertBaiterAccess, ProfessionProfileRepository profileRepository) {
        this.listeners = List.of(progressionListener, professionProfileListener, professionSettingsListener,
                questProgressionBridge, progressionTipListener);
        this.commands = List.of(progressionCommand, statsCommand);
        this.content = FeatureContent.builder()
                .leaderboards(professionLevelLeaderboard)
                .build();
        this.nodeManager = nodeManager;
        this.itemAccessService = itemAccessService;
        this.skillTreeAccess = skillTreeAccess;
        this.expertBaiterAccess = expertBaiterAccess;
        this.profileRepository = profileRepository;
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
    public FeatureContent content() {
        return content;
    }

    @Override
    public void enable() {
        nodeManager.loadNodeRegistry();
        nodeManager.loadSkills();
        itemAccessService.register(skillTreeAccess);
        itemAccessService.register(expertBaiterAccess);
    }

    @Override
    public void disable() {
        profileRepository.processStatUpdates().join();
    }

}
