package me.mykindos.betterpvp.champions.tips;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.tips.tips.AssassinTip;
import me.mykindos.betterpvp.champions.tips.tips.BruteTip;
import me.mykindos.betterpvp.champions.tips.tips.RangerTip;
import me.mykindos.betterpvp.champions.tips.tips.ReinforcedArmourTip;
import me.mykindos.betterpvp.champions.tips.tips.WarlockTip;
import me.mykindos.betterpvp.champions.tips.tips.knight.DefensiveStanceTip;
import me.mykindos.betterpvp.champions.tips.tips.knight.KnightTip;
import me.mykindos.betterpvp.champions.tips.tips.mage.ArticArmourTip;
import me.mykindos.betterpvp.champions.tips.tips.mage.MageTip;
import me.mykindos.betterpvp.champions.tips.tips.weapons.AncientWeaponTip;
import me.mykindos.betterpvp.champions.tips.tips.weapons.BoosterWeaponTip;
import me.mykindos.betterpvp.champions.tips.tips.weapons.CrossbowWeaponTip;
import me.mykindos.betterpvp.champions.tips.tips.weapons.PowerWeaponTip;
import me.mykindos.betterpvp.core.tips.Tip;

/**
 * Champions' tips about roles and weapons, one binding each.
 */
@Module
public interface ChampionsTipsModule {

    @Binds @IntoSet Tip assassinTip(AssassinTip tip);
    @Binds @IntoSet Tip bruteTip(BruteTip tip);
    @Binds @IntoSet Tip knightTip(KnightTip tip);
    @Binds @IntoSet Tip defensiveStanceTip(DefensiveStanceTip tip);
    @Binds @IntoSet Tip mageTip(MageTip tip);
    @Binds @IntoSet Tip articArmourTip(ArticArmourTip tip);
    @Binds @IntoSet Tip rangerTip(RangerTip tip);
    @Binds @IntoSet Tip warlockTip(WarlockTip tip);
    @Binds @IntoSet Tip reinforcedArmourTip(ReinforcedArmourTip tip);
    @Binds @IntoSet Tip ancientWeaponTip(AncientWeaponTip tip);
    @Binds @IntoSet Tip boosterWeaponTip(BoosterWeaponTip tip);
    @Binds @IntoSet Tip crossbowWeaponTip(CrossbowWeaponTip tip);
    @Binds @IntoSet Tip powerWeaponTip(PowerWeaponTip tip);

}
