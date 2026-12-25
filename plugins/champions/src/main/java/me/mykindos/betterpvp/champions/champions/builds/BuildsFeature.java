package me.mykindos.betterpvp.champions.champions.builds;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.builds.listeners.BuildListener;
import me.mykindos.betterpvp.champions.champions.commands.BuildCommand;
import me.mykindos.betterpvp.champions.champions.commands.SendSkillsCommand;
import me.mykindos.betterpvp.champions.champions.commands.SkillDescription;
import me.mykindos.betterpvp.champions.champions.commands.SkillsCommand;
import me.mykindos.betterpvp.champions.item.BuildSelector;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.statusbar.StatusBarController;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.List;

/**
 * Builds: editing and applying skill builds, the build selector item and the build and skill commands.
 */
public final class BuildsFeature extends BaseFeature {

    private final BuildManager buildManager;
    private final BuildSkillSlots skillSlots;
    private final StatusBarController statusBars;

    @Inject
    BuildsFeature(BuildManager buildManager,
            BuildSkillSlots skillSlots,
            StatusBarController statusBars,
            BuildListener buildListener,
            BuildCommand buildCommand,
            SkillsCommand skillsCommand,
            SendSkillsCommand sendSkillsCommand,
            SkillDescription skillDescription,
            BuildSelector buildSelector) {
        this.buildManager = buildManager;
        this.skillSlots = skillSlots;
        this.statusBars = statusBars;
        List<BaseItem> items = List.of(buildSelector);
        listen(buildListener);
        command(buildCommand, skillsCommand, sendSkillsCommand, skillDescription);
        reloadAny(items);
        provide().items(items);
    }

    @Override
    public void enable() {
        statusBars.setSkills(skillSlots);
    }

    @Override
    public void disable() {
        buildManager.flushSaves();
    }

}
