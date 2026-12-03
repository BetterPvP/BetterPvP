package me.mykindos.betterpvp.progression.profession.skill.fishing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.baitduration.BaitDurationAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.baitnonconsumptionchance.BaitNonConsumptionChanceAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchspeed.CatchSpeedAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchspeednearby.CatchSpeedNearbyAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchweight.CatchWeightAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingdoubletreasurechance.DoubleTreasureChanceListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingdurabilityreduction.FishingDurabilityReductionAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingincreasedexperience.FishingIncreasedExperienceAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingtreasurechance.TreasureChanceListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.nomoremobs.NoMoreMobsListener;
import me.mykindos.betterpvp.progression.profession.skill.fishing.swiftness.SwiftnessListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What the fishing skills and attributes do.
 */
public final class FishingSkillsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Reloadable> reloadables;

    @Inject
    FishingSkillsFeature(BaitDurationAttributeListener baitDurationAttributeListener,
                         BaitNonConsumptionChanceAttributeListener baitNonConsumptionChanceAttributeListener,
                         CatchSpeedAttributeListener catchSpeedAttributeListener,
                         CatchSpeedNearbyAttributeListener catchSpeedNearbyAttributeListener,
                         CatchWeightAttributeListener catchWeightAttributeListener,
                         DoubleTreasureChanceListener doubleTreasureChanceListener,
                         FishingDurabilityReductionAttributeListener fishingDurabilityReductionAttributeListener,
                         FishingIncreasedExperienceAttributeListener fishingIncreasedExperienceAttributeListener,
                         TreasureChanceListener treasureChanceListener, NoMoreMobsListener noMoreMobsListener,
                         SwiftnessListener swiftnessListener) {
        this.listeners = List.of(baitDurationAttributeListener, baitNonConsumptionChanceAttributeListener,
                catchSpeedAttributeListener, catchSpeedNearbyAttributeListener, catchWeightAttributeListener,
                doubleTreasureChanceListener, fishingDurabilityReductionAttributeListener,
                fishingIncreasedExperienceAttributeListener, treasureChanceListener, noMoreMobsListener,
                swiftnessListener);
        this.reloadables = List.of(treasureChanceListener);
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
