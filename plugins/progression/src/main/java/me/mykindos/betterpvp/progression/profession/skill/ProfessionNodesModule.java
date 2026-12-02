package me.mykindos.betterpvp.progression.profession.skill;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.progression.profession.skill.fishing.aggressiverodder.AggressiveRodder;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.BaitMultiplierAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.BaitRadiusAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.baitduration.BaitDurationAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.baitnonconsumptionchance.BaitNonConsumptionChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchspeed.CatchSpeedAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchspeednearby.CatchSpeedNearbyAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.catchweight.CatchWeightAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingdoubletreasurechance.FishingDoubleTreasureChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingdurabilityreduction.FishingDurabilityReductionAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingincreasedexperience.FishingIncreasedExperienceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.attributes.fishingtreasurechance.FishingTreasureChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.fishing.basefishing.BaseFishing;
import me.mykindos.betterpvp.progression.profession.skill.fishing.expertbaiter.ExpertBaiter;
import me.mykindos.betterpvp.progression.profession.skill.fishing.nomoremobs.NoMoreMobs;
import me.mykindos.betterpvp.progression.profession.skill.fishing.swiftness.Swiftness;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.fortune.FortuneAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.goldenchance.GoldenChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.goldenyield.GoldenYieldAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.increasedexperience.MiningIncreasedExperienceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.oreinfusion.OreInfusionAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.pickaxepreservation.MiningPickaxePreservationAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.salvagerstouch.SalvagersTouchAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.stoneefficiency.StoneEfficiencyAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.attributes.treasuretrigger.TreasureTriggerAttribute;
import me.mykindos.betterpvp.progression.profession.skill.mining.buriedcache.BuriedCache;
import me.mykindos.betterpvp.progression.profession.skill.mining.gildeddiscovery.GildedDiscovery;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.autoreplant.WoodcuttingAutoReplantAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.barkchance.BarkChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.barkmultiplier.WoodcuttingBarkMultiplierAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.compactedlog.WoodcuttingCompactedLogAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.doubletreasurechance.WoodcuttingDoubleTreasureChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.extralogs.WoodcuttingExtraLogsAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.increasedexperience.WoodcuttingIncreasedExperienceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.treasurechance.WoodcuttingTreasureChanceAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.attributes.treefellercooldown.TreeFellerCooldownAttribute;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.forestflourisher.ForestFlourisher;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.AcaciaSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.BirchSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.CherrySaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.DarkOakSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.JungleSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.MangroveSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.PaleOakSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.sapling.SpruceSaplingSkill;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.treecompactor.TreeCompactor;

import java.util.Set;

/**
 * Every profession skill and attribute, so the node registry can look them up by their {@code @NodeId}.
 * A new skill or attribute goes in here, and {@code ProgressionFeatureBindingTest} fails until it does.
 */
@Module
public interface ProfessionNodesModule {

    @Provides
    @ElementsIntoSet
    static Set<IProfessionSkill> skills(AcaciaSaplingSkill acaciaSaplingSkill, AggressiveRodder aggressiveRodder,
            BaseFishing baseFishing, BirchSaplingSkill birchSaplingSkill, BuriedCache buriedCache,
            CherrySaplingSkill cherrySaplingSkill, DarkOakSaplingSkill darkOakSaplingSkill, ExpertBaiter expertBaiter,
            GildedDiscovery gildedDiscovery, JungleSaplingSkill jungleSaplingSkill,
            MangroveSaplingSkill mangroveSaplingSkill, NoMoreMobs noMoreMobs, PaleOakSaplingSkill paleOakSaplingSkill,
            SpruceSaplingSkill spruceSaplingSkill, Swiftness swiftness, TreeCompactor treeCompactor) {
        return Set.of(acaciaSaplingSkill, aggressiveRodder, baseFishing, birchSaplingSkill, buriedCache,
                cherrySaplingSkill, darkOakSaplingSkill, expertBaiter, gildedDiscovery, jungleSaplingSkill,
                mangroveSaplingSkill, noMoreMobs, paleOakSaplingSkill, spruceSaplingSkill, swiftness, treeCompactor);
    }

    @Provides
    @ElementsIntoSet
    static Set<IProfessionAttribute> attributes(BaitDurationAttribute baitDurationAttribute,
            BaitMultiplierAttribute baitMultiplierAttribute,
            BaitNonConsumptionChanceAttribute baitNonConsumptionChanceAttribute, BaitRadiusAttribute baitRadiusAttribute,
            BarkChanceAttribute barkChanceAttribute, CatchSpeedAttribute catchSpeedAttribute,
            CatchSpeedNearbyAttribute catchSpeedNearbyAttribute, CatchWeightAttribute catchWeightAttribute,
            FishingDoubleTreasureChanceAttribute fishingDoubleTreasureChanceAttribute,
            FishingDurabilityReductionAttribute fishingDurabilityReductionAttribute,
            FishingIncreasedExperienceAttribute fishingIncreasedExperienceAttribute,
            FishingTreasureChanceAttribute fishingTreasureChanceAttribute, ForestFlourisher forestFlourisher,
            FortuneAttribute fortuneAttribute, GoldenChanceAttribute goldenChanceAttribute,
            GoldenYieldAttribute goldenYieldAttribute,
            MiningIncreasedExperienceAttribute miningIncreasedExperienceAttribute,
            MiningPickaxePreservationAttribute miningPickaxePreservationAttribute,
            OreInfusionAttribute oreInfusionAttribute, SalvagersTouchAttribute salvagersTouchAttribute,
            StoneEfficiencyAttribute stoneEfficiencyAttribute, TreasureTriggerAttribute treasureTriggerAttribute,
            TreeFellerCooldownAttribute treeFellerCooldownAttribute,
            WoodcuttingAutoReplantAttribute woodcuttingAutoReplantAttribute,
            WoodcuttingBarkMultiplierAttribute woodcuttingBarkMultiplierAttribute,
            WoodcuttingCompactedLogAttribute woodcuttingCompactedLogAttribute,
            WoodcuttingDoubleTreasureChanceAttribute woodcuttingDoubleTreasureChanceAttribute,
            WoodcuttingExtraLogsAttribute woodcuttingExtraLogsAttribute,
            WoodcuttingIncreasedExperienceAttribute woodcuttingIncreasedExperienceAttribute,
            WoodcuttingTreasureChanceAttribute woodcuttingTreasureChanceAttribute) {
        return Set.of(baitDurationAttribute, baitMultiplierAttribute, baitNonConsumptionChanceAttribute,
                baitRadiusAttribute, barkChanceAttribute, catchSpeedAttribute, catchSpeedNearbyAttribute,
                catchWeightAttribute, fishingDoubleTreasureChanceAttribute, fishingDurabilityReductionAttribute,
                fishingIncreasedExperienceAttribute, fishingTreasureChanceAttribute, forestFlourisher,
                fortuneAttribute, goldenChanceAttribute, goldenYieldAttribute, miningIncreasedExperienceAttribute,
                miningPickaxePreservationAttribute, oreInfusionAttribute, salvagersTouchAttribute,
                stoneEfficiencyAttribute, treasureTriggerAttribute, treeFellerCooldownAttribute,
                woodcuttingAutoReplantAttribute, woodcuttingBarkMultiplierAttribute, woodcuttingCompactedLogAttribute,
                woodcuttingDoubleTreasureChanceAttribute, woodcuttingExtraLogsAttribute,
                woodcuttingIncreasedExperienceAttribute, woodcuttingTreasureChanceAttribute);
    }

}
