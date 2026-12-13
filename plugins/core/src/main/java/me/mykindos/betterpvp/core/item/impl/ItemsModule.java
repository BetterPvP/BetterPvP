package me.mykindos.betterpvp.core.item.impl;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.core.item.BaseItem;

/**
 * Core's items, one binding each. A new item in this package is bound here, and {@code ItemsModuleTest} fails until
 * it is.
 */
@Module
public interface ItemsModule {

    @Binds @IntoSet @CoreItems BaseItem aetherCore(AetherCore item);
    @Binds @IntoSet @CoreItems BaseItem alligatorScale(AlligatorScale item);
    @Binds @IntoSet @CoreItems BaseItem anchorStone(AnchorStone item);
    @Binds @IntoSet @CoreItems BaseItem ancientAxe(AncientAxe item);
    @Binds @IntoSet @CoreItems BaseItem ancientHoe(AncientHoe item);
    @Binds @IntoSet @CoreItems BaseItem ancientPickaxe(AncientPickaxe item);
    @Binds @IntoSet @CoreItems BaseItem ancientShovel(AncientShovel item);
    @Binds @IntoSet @CoreItems BaseItem ancientSword(AncientSword item);
    @Binds @IntoSet @CoreItems BaseItem attunementStone(AttunementStone item);
    @Binds @IntoSet @CoreItems BaseItem blackroot(Blackroot item);
    @Binds @IntoSet @CoreItems BaseItem bloomstone(Bloomstone item);
    @Binds @IntoSet @CoreItems BaseItem boosterAxe(BoosterAxe item);
    @Binds @IntoSet @CoreItems BaseItem boosterHoe(BoosterHoe item);
    @Binds @IntoSet @CoreItems BaseItem boosterShovel(BoosterShovel item);
    @Binds @IntoSet @CoreItems BaseItem boosterSword(BoosterSword item);
    @Binds @IntoSet @CoreItems BaseItem bow(Bow item);
    @Binds @IntoSet @CoreItems BaseItem bronzePlate(BronzePlate item);
    @Binds @IntoSet @CoreItems BaseItem burntRemnant(BurntRemnant item);
    @Binds @IntoSet @CoreItems BaseItem charcoalItem(CharcoalItem item);
    @Binds @IntoSet @CoreItems BaseItem cloth(Cloth item);
    @Binds @IntoSet @CoreItems BaseItem coalBlockItem(CoalBlockItem item);
    @Binds @IntoSet @CoreItems BaseItem coalItem(CoalItem item);
    @Binds @IntoSet @CoreItems BaseItem colossusFragment(ColossusFragment item);
    @Binds @IntoSet @CoreItems BaseItem crown(Crown item);
    @Binds @IntoSet @CoreItems BaseItem crudeAxe(CrudeAxe item);
    @Binds @IntoSet @CoreItems BaseItem crudeHoe(CrudeHoe item);
    @Binds @IntoSet @CoreItems BaseItem crudePickaxe(CrudePickaxe item);
    @Binds @IntoSet @CoreItems BaseItem crudeShovel(CrudeShovel item);
    @Binds @IntoSet @CoreItems BaseItem crudeSword(CrudeSword item);
    @Binds @IntoSet @CoreItems BaseItem cutEmerald(CutEmerald item);
    @Binds @IntoSet @CoreItems BaseItem cutStone(CutStone item);
    @Binds @IntoSet @CoreItems BaseItem divineAmulet(DivineAmulet item);
    @Binds @IntoSet @CoreItems BaseItem durakHandle(DurakHandle item);
    @Binds @IntoSet @CoreItems BaseItem duskhide(Duskhide item);
    @Binds @IntoSet @CoreItems BaseItem elderwoodCore(ElderwoodCore item);
    @Binds @IntoSet @CoreItems BaseItem emeraldTalisman(EmeraldTalisman item);
    @Binds @IntoSet @CoreItems BaseItem eternalFlame(EternalFlame item);
    @Binds @IntoSet @CoreItems BaseItem fangOfTheDeep(FangOfTheDeep item);
    @Binds @IntoSet @CoreItems BaseItem featherOfZephyr(FeatherOfZephyr item);
    @Binds @IntoSet @CoreItems BaseItem fishingRod(FishingRod item);
    @Binds @IntoSet @CoreItems BaseItem forgeSpike(ForgeSpike item);
    @Binds @IntoSet @CoreItems BaseItem goblinBlood(GoblinBlood item);
    @Binds @IntoSet @CoreItems BaseItem goblinMask(GoblinMask item);
    @Binds @IntoSet @CoreItems BaseItem hammer(Hammer item);
    @Binds @IntoSet @CoreItems BaseItem healthPotion(HealthPotion item);
    @Binds @IntoSet @CoreItems BaseItem ichor(Ichor item);
    @Binds @IntoSet @CoreItems BaseItem infectedBloomingCrystal(InfectedBloomingCrystal item);
    @Binds @IntoSet @CoreItems BaseItem ironPlate(IronPlate item);
    @Binds @IntoSet @CoreItems BaseItem leather(Leather item);
    @Binds @IntoSet @CoreItems BaseItem leatherCloth(LeatherCloth item);
    @Binds @IntoSet @CoreItems BaseItem leatherFabric(LeatherFabric item);
    @Binds @IntoSet @CoreItems BaseItem leatherPiece(LeatherPiece item);
    @Binds @IntoSet @CoreItems BaseItem liquidStar(LiquidStar item);
    @Binds @IntoSet @CoreItems BaseItem magicEssence(MagicEssence item);
    @Binds @IntoSet @CoreItems BaseItem magicSeal(MagicSeal item);
    @Binds @IntoSet @CoreItems BaseItem magneticShard(MagneticShard item);
    @Binds @IntoSet @CoreItems BaseItem meridianOrb(MeridianOrb item);
    @Binds @IntoSet @CoreItems BaseItem mirrorOfKalandra(MirrorOfKalandra item);
    @Binds @IntoSet @CoreItems BaseItem overchargedCrystal(OverchargedCrystal item);
    @Binds @IntoSet @CoreItems BaseItem poisonIvy(PoisonIvy item);
    @Binds @IntoSet @CoreItems BaseItem polariteChunk(PolariteChunk item);
    @Binds @IntoSet @CoreItems BaseItem powerAxe(PowerAxe item);
    @Binds @IntoSet @CoreItems BaseItem powerHoe(PowerHoe item);
    @Binds @IntoSet @CoreItems BaseItem powerPickaxe(PowerPickaxe item);
    @Binds @IntoSet @CoreItems BaseItem powerShovel(PowerShovel item);
    @Binds @IntoSet @CoreItems BaseItem powerSword(PowerSword item);
    @Binds @IntoSet @CoreItems BaseItem razorEdge(RazorEdge item);
    @Binds @IntoSet @CoreItems BaseItem reapersEdge(ReapersEdge item);
    @Binds @IntoSet @CoreItems BaseItem rope(Rope item);
    @Binds @IntoSet @CoreItems BaseItem runicDust(RunicDust item);
    @Binds @IntoSet @CoreItems BaseItem runicPlate(RunicPlate item);
    @Binds @IntoSet @CoreItems BaseItem rusticAxe(RusticAxe item);
    @Binds @IntoSet @CoreItems BaseItem rusticHoe(RusticHoe item);
    @Binds @IntoSet @CoreItems BaseItem rusticPickaxe(RusticPickaxe item);
    @Binds @IntoSet @CoreItems BaseItem rusticShovel(RusticShovel item);
    @Binds @IntoSet @CoreItems BaseItem rusticSword(RusticSword item);
    @Binds @IntoSet @CoreItems BaseItem scrollOfTheUndead(ScrollOfTheUndead item);
    @Binds @IntoSet @CoreItems BaseItem shadowQuill(ShadowQuill item);
    @Binds @IntoSet @CoreItems BaseItem standardAxe(StandardAxe item);
    @Binds @IntoSet @CoreItems BaseItem standardHoe(StandardHoe item);
    @Binds @IntoSet @CoreItems BaseItem standardPickaxe(StandardPickaxe item);
    @Binds @IntoSet @CoreItems BaseItem standardShovel(StandardShovel item);
    @Binds @IntoSet @CoreItems BaseItem standardSword(StandardSword item);
    @Binds @IntoSet @CoreItems BaseItem stone(Stone item);
    @Binds @IntoSet @CoreItems BaseItem stormInABottle(StormInABottle item);
    @Binds @IntoSet @CoreItems BaseItem stormsteelPlate(StormsteelPlate item);
    @Binds @IntoSet @CoreItems BaseItem temperedPin(TemperedPin item);
    @Binds @IntoSet @CoreItems BaseItem tornCloth(TornCloth item);
    @Binds @IntoSet @CoreItems BaseItem toxicCrystal(ToxicCrystal item);
    @Binds @IntoSet @CoreItems BaseItem toxicDust(ToxicDust item);
    @Binds @IntoSet @CoreItems BaseItem toxicGem(ToxicGem item);
    @Binds @IntoSet @CoreItems BaseItem toxicMoss(ToxicMoss item);
    @Binds @IntoSet @CoreItems BaseItem unholyGrail(UnholyGrail item);
    @Binds @IntoSet @CoreItems BaseItem vine(Vine item);
    @Binds @IntoSet @CoreItems BaseItem voidSphere(VoidSphere item);
    @Binds @IntoSet @CoreItems BaseItem voidglassCore(VoidglassCore item);
    @Binds @IntoSet @CoreItems BaseItem volticShield(VolticShield item);

}
