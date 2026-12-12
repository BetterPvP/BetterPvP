package me.mykindos.betterpvp.progression.profession.skill.fishing;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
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

/**
 * What the fishing skills and attributes do.
 */
public final class FishingSkillsFeature extends BaseFeature {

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
        listen(baitDurationAttributeListener, baitNonConsumptionChanceAttributeListener,
                catchSpeedAttributeListener, catchSpeedNearbyAttributeListener, catchWeightAttributeListener,
                doubleTreasureChanceListener, fishingDurabilityReductionAttributeListener,
                fishingIncreasedExperienceAttributeListener, treasureChanceListener, noMoreMobsListener,
                swiftnessListener);
        reload(treasureChanceListener);
    }

}
