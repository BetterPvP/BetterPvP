package me.mykindos.betterpvp.progression.profession.skill.woodcutting;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.autoreplant.AutoReplantAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.barkchance.BarkChanceAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.barkmultiplier.BarkMultiplierAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.compactedlog.CompactedLogAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.doubletreasurechance.WoodcuttingDoubleTreasureChanceListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.extralogs.ExtraLogsAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.increasedexperience.WoodcuttingIncreasedExperienceAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.treasurechance.WoodcuttingTreasureChanceListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.forestflourisher.ForestFlourisherListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.SaplingSkillListener;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.treecompactor.TreeCompactorListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What the woodcutting skills and attributes do.
 */
public final class WoodcuttingSkillsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Reloadable> reloadables;

    @Inject
    WoodcuttingSkillsFeature(AutoReplantAttributeListener autoReplantAttributeListener,
                             BarkChanceAttributeListener barkChanceAttributeListener,
                             BarkMultiplierAttributeListener barkMultiplierAttributeListener,
                             CompactedLogAttributeListener compactedLogAttributeListener,
                             WoodcuttingDoubleTreasureChanceListener woodcuttingDoubleTreasureChanceListener,
                             ExtraLogsAttributeListener extraLogsAttributeListener,
                             WoodcuttingIncreasedExperienceAttributeListener woodcuttingIncreasedExperienceAttributeListener,
                             WoodcuttingTreasureChanceListener woodcuttingTreasureChanceListener,
                             ForestFlourisherListener forestFlourisherListener,
                             SaplingSkillListener saplingSkillListener, TreeCompactorListener treeCompactorListener) {
        this.listeners = List.of(autoReplantAttributeListener, barkChanceAttributeListener,
                barkMultiplierAttributeListener, compactedLogAttributeListener,
                woodcuttingDoubleTreasureChanceListener, extraLogsAttributeListener,
                woodcuttingIncreasedExperienceAttributeListener, woodcuttingTreasureChanceListener,
                forestFlourisherListener, saplingSkillListener, treeCompactorListener);
        this.reloadables = List.of(woodcuttingTreasureChanceListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return reloadables;
    }

}
