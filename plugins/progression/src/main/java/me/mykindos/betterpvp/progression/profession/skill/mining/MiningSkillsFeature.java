package me.mykindos.betterpvp.progression.profession.skill.mining;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.fortune.FortuneAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.increasedexperience.MiningIncreasedExperienceAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.oreinfusion.OreInfusionAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.oreinfusion.OreInfusionAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.pickaxepreservation.MiningPickaxePreservationAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.salvagerstouch.SalvagersTouchAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.stoneefficiency.StoneEfficiencyAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.buriedcache.BuriedCacheListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.gildeddiscovery.GildedDiscoveryListener;

/**
 * What the mining skills and attributes do.
 */
public final class MiningSkillsFeature extends BaseFeature {

    @Inject
    MiningSkillsFeature(FortuneAttributeListener fortuneAttributeListener,
                        MiningIncreasedExperienceAttributeListener miningIncreasedExperienceAttributeListener,
                        OreInfusionAttributeListener oreInfusionAttributeListener,
                        MiningPickaxePreservationAttributeListener miningPickaxePreservationAttributeListener,
                        SalvagersTouchAttributeListener salvagersTouchAttributeListener,
                        StoneEfficiencyAttributeListener stoneEfficiencyAttributeListener,
                        BuriedCacheListener buriedCacheListener, GildedDiscoveryListener gildedDiscoveryListener,
                        OreInfusionAttribute oreInfusionAttribute) {
        listen(fortuneAttributeListener, miningIncreasedExperienceAttributeListener,
                oreInfusionAttributeListener, miningPickaxePreservationAttributeListener,
                salvagersTouchAttributeListener, stoneEfficiencyAttributeListener, buriedCacheListener,
                gildedDiscoveryListener);
        reload(oreInfusionAttribute);
    }

}
