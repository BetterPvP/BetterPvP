package me.mykindos.betterpvp.core.item.impl;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.Set;

/**
 * Core's items. A new item in this package is added here, and {@code ItemsModuleTest} fails until it is.
 */
@Module
public interface ItemsModule {

    @Provides
    @ElementsIntoSet
    @CoreItems
    static Set<BaseItem> items(AetherCore aetherCore, AlligatorScale alligatorScale, AnchorStone anchorStone,
                               AncientAxe ancientAxe, AncientHoe ancientHoe, AncientPickaxe ancientPickaxe,
                               AncientShovel ancientShovel, AncientSword ancientSword, AttunementStone attunementStone,
                               Blackroot blackroot, Bloomstone bloomstone, BoosterAxe boosterAxe, BoosterHoe boosterHoe,
                               BoosterShovel boosterShovel, BoosterSword boosterSword, Bow bow, BronzePlate bronzePlate,
                               BurntRemnant burntRemnant, CharcoalItem charcoalItem, Cloth cloth,
                               CoalBlockItem coalBlockItem, CoalItem coalItem, ColossusFragment colossusFragment,
                               Crown crown, CrudeAxe crudeAxe, CrudeHoe crudeHoe, CrudePickaxe crudePickaxe,
                               CrudeShovel crudeShovel, CrudeSword crudeSword, CutEmerald cutEmerald, CutStone cutStone,
                               DivineAmulet divineAmulet, DurakHandle durakHandle, Duskhide duskhide,
                               ElderwoodCore elderwoodCore, EmeraldTalisman emeraldTalisman, EternalFlame eternalFlame,
                               FangOfTheDeep fangOfTheDeep, FeatherOfZephyr featherOfZephyr, FishingRod fishingRod,
                               ForgeSpike forgeSpike, GoblinBlood goblinBlood, GoblinMask goblinMask, Hammer hammer,
                               HealthPotion healthPotion, Ichor ichor, InfectedBloomingCrystal infectedBloomingCrystal,
                               IronPlate ironPlate, Leather leather, LeatherCloth leatherCloth,
                               LeatherFabric leatherFabric, LeatherPiece leatherPiece, LiquidStar liquidStar,
                               MagicEssence magicEssence, MagicSeal magicSeal, MagneticShard magneticShard,
                               MeridianOrb meridianOrb, MirrorOfKalandra mirrorOfKalandra,
                               OverchargedCrystal overchargedCrystal, PoisonIvy poisonIvy, PolariteChunk polariteChunk,
                               PowerAxe powerAxe, PowerHoe powerHoe, PowerPickaxe powerPickaxe, PowerShovel powerShovel,
                               PowerSword powerSword, RazorEdge razorEdge, ReapersEdge reapersEdge, Rope rope,
                               RunicDust runicDust, RunicPlate runicPlate, RusticAxe rusticAxe, RusticHoe rusticHoe,
                               RusticPickaxe rusticPickaxe, RusticShovel rusticShovel, RusticSword rusticSword,
                               ScrollOfTheUndead scrollOfTheUndead, ShadowQuill shadowQuill, StandardAxe standardAxe,
                               StandardHoe standardHoe, StandardPickaxe standardPickaxe, StandardShovel standardShovel,
                               StandardSword standardSword, Stone stone, StormInABottle stormInABottle,
                               StormsteelPlate stormsteelPlate, TemperedPin temperedPin, TornCloth tornCloth,
                               ToxicCrystal toxicCrystal, ToxicDust toxicDust, ToxicGem toxicGem, ToxicMoss toxicMoss,
                               UnholyGrail unholyGrail, Vine vine, VoidSphere voidSphere, VoidglassCore voidglassCore,
                               VolticShield volticShield) {
        return Set.of(aetherCore, alligatorScale, anchorStone, ancientAxe, ancientHoe, ancientPickaxe, ancientShovel,
                ancientSword, attunementStone, blackroot, bloomstone, boosterAxe, boosterHoe, boosterShovel,
                boosterSword, bow, bronzePlate, burntRemnant, charcoalItem, cloth, coalBlockItem, coalItem,
                colossusFragment, crown, crudeAxe, crudeHoe, crudePickaxe, crudeShovel, crudeSword, cutEmerald,
                cutStone, divineAmulet, durakHandle, duskhide, elderwoodCore, emeraldTalisman, eternalFlame,
                fangOfTheDeep, featherOfZephyr, fishingRod, forgeSpike, goblinBlood, goblinMask, hammer, healthPotion,
                ichor, infectedBloomingCrystal, ironPlate, leather, leatherCloth, leatherFabric, leatherPiece,
                liquidStar, magicEssence, magicSeal, magneticShard, meridianOrb, mirrorOfKalandra, overchargedCrystal,
                poisonIvy, polariteChunk, powerAxe, powerHoe, powerPickaxe, powerShovel, powerSword, razorEdge,
                reapersEdge, rope, runicDust, runicPlate, rusticAxe, rusticHoe, rusticPickaxe, rusticShovel,
                rusticSword, scrollOfTheUndead, shadowQuill, standardAxe, standardHoe, standardPickaxe, standardShovel,
                standardSword, stone, stormInABottle, stormsteelPlate, temperedPin, tornCloth, toxicCrystal, toxicDust,
                toxicGem, toxicMoss, unholyGrail, vine, voidSphere, voidglassCore, volticShield);
    }

}
