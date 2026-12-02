package me.mykindos.betterpvp.champions.tips;

import jakarta.inject.Inject;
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
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.tips.Tip;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Tips about roles and weapons.
 */
public final class TipsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Tip> tips;

    @Inject
    TipsFeature(ChampionsTipListener championsTipListener,
            AssassinTip assassinTip,
            BruteTip bruteTip,
            KnightTip knightTip,
            DefensiveStanceTip defensiveStanceTip,
            MageTip mageTip,
            ArticArmourTip articArmourTip,
            RangerTip rangerTip,
            WarlockTip warlockTip,
            ReinforcedArmourTip reinforcedArmourTip,
            AncientWeaponTip ancientWeaponTip,
            BoosterWeaponTip boosterWeaponTip,
            CrossbowWeaponTip crossbowWeaponTip,
            PowerWeaponTip powerWeaponTip) {
        this.listeners = List.of(championsTipListener);
        this.tips = List.of(assassinTip, bruteTip, knightTip, defensiveStanceTip, mageTip, articArmourTip, rangerTip,
                warlockTip, reinforcedArmourTip, ancientWeaponTip, boosterWeaponTip, crossbowWeaponTip, powerWeaponTip);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .tips(tips.toArray(Tip[]::new))
                .build();
    }

}
