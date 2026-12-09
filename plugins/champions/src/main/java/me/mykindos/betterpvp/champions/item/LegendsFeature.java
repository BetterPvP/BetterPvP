package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.item.bloomrot.Bloomrot;
import me.mykindos.betterpvp.champions.item.corebrand.CascadeAbility;
import me.mykindos.betterpvp.champions.item.corebrand.Corebrand;
import me.mykindos.betterpvp.champions.item.scythe.ScytheOfTheFallenLord;
import me.mykindos.betterpvp.champions.item.scythe.SoulHarvestAbility;
import me.mykindos.betterpvp.champions.item.thornfang.Thornfang;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.List;

/**
 * Legendary weapons and the abilities that listen for their use.
 */
public final class LegendsFeature extends BaseFeature {

    @Inject
    LegendsFeature(GiantsBroadsword giantsBroadsword,
            MeridianScepter meridianScepter,
            CascadeAbility cascadeAbility,
            SoulHarvestAbility soulHarvestAbility,
            AlligatorsTooth alligatorsTooth,
            Bloomrot bloomrot,
            Corebrand corebrand,
            HyperAxe hyperAxe,
            Ivybolt ivybolt,
            MagneticMaul magneticMaul,
            Mjolnir mjolnir,
            Rake rake,
            ScytheOfTheFallenLord scytheOfTheFallenLord,
            Thornfang thornfang,
            ThunderclapAegis thunderclapAegis,
            WindBlade windBlade) {
        List<BaseItem> items = List.of(alligatorsTooth, bloomrot, corebrand, giantsBroadsword, hyperAxe, ivybolt,
                magneticMaul, meridianScepter, mjolnir, rake, scytheOfTheFallenLord, thornfang, thunderclapAegis,
                windBlade);
        listen(giantsBroadsword, cascadeAbility, soulHarvestAbility);
        tick(meridianScepter);
        reloadAny(items);
        provide().items(items);
    }

}
