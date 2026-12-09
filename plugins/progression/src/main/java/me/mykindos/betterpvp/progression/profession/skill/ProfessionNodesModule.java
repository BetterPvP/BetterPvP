package me.mykindos.betterpvp.progression.profession.skill;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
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

/**
 * Every profession skill and attribute, so the node registry can look them up by their {@code @NodeId}.
 * A new skill or attribute goes in here, and {@code ProgressionFeatureBindingTest} fails until it does.
 */
@Module
public interface ProfessionNodesModule {

    @Binds @IntoSet
    IProfessionSkill acaciaSaplingSkill(AcaciaSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill aggressiveRodder(AggressiveRodder skill);

    @Binds @IntoSet
    IProfessionSkill baseFishing(BaseFishing skill);

    @Binds @IntoSet
    IProfessionSkill birchSaplingSkill(BirchSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill buriedCache(BuriedCache skill);

    @Binds @IntoSet
    IProfessionSkill cherrySaplingSkill(CherrySaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill darkOakSaplingSkill(DarkOakSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill expertBaiter(ExpertBaiter skill);

    @Binds @IntoSet
    IProfessionSkill gildedDiscovery(GildedDiscovery skill);

    @Binds @IntoSet
    IProfessionSkill jungleSaplingSkill(JungleSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill mangroveSaplingSkill(MangroveSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill noMoreMobs(NoMoreMobs skill);

    @Binds @IntoSet
    IProfessionSkill paleOakSaplingSkill(PaleOakSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill spruceSaplingSkill(SpruceSaplingSkill skill);

    @Binds @IntoSet
    IProfessionSkill swiftness(Swiftness skill);

    @Binds @IntoSet
    IProfessionSkill treeCompactor(TreeCompactor skill);

    @Binds @IntoSet
    IProfessionAttribute baitDurationAttribute(BaitDurationAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute baitMultiplierAttribute(BaitMultiplierAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute baitNonConsumptionChanceAttribute(BaitNonConsumptionChanceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute baitRadiusAttribute(BaitRadiusAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute barkChanceAttribute(BarkChanceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute catchSpeedAttribute(CatchSpeedAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute catchSpeedNearbyAttribute(CatchSpeedNearbyAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute catchWeightAttribute(CatchWeightAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute fishingDoubleTreasureChanceAttribute(FishingDoubleTreasureChanceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute fishingDurabilityReductionAttribute(FishingDurabilityReductionAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute fishingIncreasedExperienceAttribute(FishingIncreasedExperienceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute fishingTreasureChanceAttribute(FishingTreasureChanceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute forestFlourisher(ForestFlourisher attribute);

    @Binds @IntoSet
    IProfessionAttribute fortuneAttribute(FortuneAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute goldenChanceAttribute(GoldenChanceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute goldenYieldAttribute(GoldenYieldAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute miningIncreasedExperienceAttribute(MiningIncreasedExperienceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute miningPickaxePreservationAttribute(MiningPickaxePreservationAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute oreInfusionAttribute(OreInfusionAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute salvagersTouchAttribute(SalvagersTouchAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute stoneEfficiencyAttribute(StoneEfficiencyAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute treasureTriggerAttribute(TreasureTriggerAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute treeFellerCooldownAttribute(TreeFellerCooldownAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingAutoReplantAttribute(WoodcuttingAutoReplantAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingBarkMultiplierAttribute(WoodcuttingBarkMultiplierAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingCompactedLogAttribute(WoodcuttingCompactedLogAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingDoubleTreasureChanceAttribute(WoodcuttingDoubleTreasureChanceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingExtraLogsAttribute(WoodcuttingExtraLogsAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingIncreasedExperienceAttribute(WoodcuttingIncreasedExperienceAttribute attribute);

    @Binds @IntoSet
    IProfessionAttribute woodcuttingTreasureChanceAttribute(WoodcuttingTreasureChanceAttribute attribute);

}
