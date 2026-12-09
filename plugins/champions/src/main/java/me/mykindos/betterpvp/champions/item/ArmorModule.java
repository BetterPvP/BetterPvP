package me.mykindos.betterpvp.champions.item;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.core.item.BaseItem;

/**
 * Role armour, plain and reinforced, one binding each.
 */
@Module
public interface ArmorModule {

    @Binds @IntoSet @RoleArmor BaseItem assassinHelmet(AssassinHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem assassinChestplate(AssassinChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem assassinLeggings(AssassinLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem assassinBoots(AssassinBoots item);
    @Binds @IntoSet @RoleArmor BaseItem bruteHelmet(BruteHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem bruteChestplate(BruteChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem bruteLeggings(BruteLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem bruteBoots(BruteBoots item);
    @Binds @IntoSet @RoleArmor BaseItem knightHelmet(KnightHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem knightChestplate(KnightChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem knightLeggings(KnightLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem knightBoots(KnightBoots item);
    @Binds @IntoSet @RoleArmor BaseItem mageHelmet(MageHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem mageChestplate(MageChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem mageLeggings(MageLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem mageBoots(MageBoots item);
    @Binds @IntoSet @RoleArmor BaseItem rangerHelmet(RangerHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem rangerChestplate(RangerChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem rangerLeggings(RangerLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem rangerBoots(RangerBoots item);
    @Binds @IntoSet @RoleArmor BaseItem warlockHelmet(WarlockHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem warlockChestplate(WarlockChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem warlockLeggings(WarlockLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem warlockBoots(WarlockBoots item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedAssassinHelmet(ReinforcedAssassinHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedAssassinChestplate(ReinforcedAssassinChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedAssassinLeggings(ReinforcedAssassinLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedAssassinBoots(ReinforcedAssassinBoots item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedBruteHelmet(ReinforcedBruteHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedBruteChestplate(ReinforcedBruteChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedBruteLeggings(ReinforcedBruteLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedBruteBoots(ReinforcedBruteBoots item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedKnightHelmet(ReinforcedKnightHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedKnightChestplate(ReinforcedKnightChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedKnightLeggings(ReinforcedKnightLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedKnightBoots(ReinforcedKnightBoots item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedMageHelmet(ReinforcedMageHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedMageChestplate(ReinforcedMageChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedMageLeggings(ReinforcedMageLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedMageBoots(ReinforcedMageBoots item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedRangerHelmet(ReinforcedRangerHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedRangerChestplate(ReinforcedRangerChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedRangerLeggings(ReinforcedRangerLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedRangerBoots(ReinforcedRangerBoots item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedWarlockHelmet(ReinforcedWarlockHelmet item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedWarlockChestplate(ReinforcedWarlockChestplate item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedWarlockLeggings(ReinforcedWarlockLeggings item);
    @Binds @IntoSet @RoleArmor BaseItem reinforcedWarlockBoots(ReinforcedWarlockBoots item);

}
