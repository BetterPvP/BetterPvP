package me.mykindos.betterpvp.progression.profession.skill.mining;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.fortune.FortuneAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.increasedexperience.MiningIncreasedExperienceAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.oreinfusion.OreInfusionAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.oreinfusion.OreInfusionAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.pickaxepreservation.MiningPickaxePreservationAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.salvagerstouch.SalvagersTouchAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.stoneefficiency.StoneEfficiencyAttributeListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.buriedcache.BuriedCacheListener;
import me.mykindos.betterpvp.progression.profession.skill.mining.gildeddiscovery.GildedDiscoveryListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What the mining skills and attributes do.
 */
public final class MiningSkillsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Reloadable> reloadables;

    @Inject
    MiningSkillsFeature(FortuneAttributeListener fortuneAttributeListener,
                        MiningIncreasedExperienceAttributeListener miningIncreasedExperienceAttributeListener,
                        OreInfusionAttributeListener oreInfusionAttributeListener,
                        MiningPickaxePreservationAttributeListener miningPickaxePreservationAttributeListener,
                        SalvagersTouchAttributeListener salvagersTouchAttributeListener,
                        StoneEfficiencyAttributeListener stoneEfficiencyAttributeListener,
                        BuriedCacheListener buriedCacheListener, GildedDiscoveryListener gildedDiscoveryListener,
                        OreInfusionAttribute oreInfusionAttribute) {
        this.listeners = List.of(fortuneAttributeListener, miningIncreasedExperienceAttributeListener,
                oreInfusionAttributeListener, miningPickaxePreservationAttributeListener,
                salvagersTouchAttributeListener, stoneEfficiencyAttributeListener, buriedCacheListener,
                gildedDiscoveryListener);
        this.reloadables = List.of(oreInfusionAttribute);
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
