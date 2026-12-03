package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.item.bloomrot.Bloomrot;
import me.mykindos.betterpvp.champions.item.corebrand.CascadeAbility;
import me.mykindos.betterpvp.champions.item.corebrand.Corebrand;
import me.mykindos.betterpvp.champions.item.scythe.ScytheOfTheFallenLord;
import me.mykindos.betterpvp.champions.item.scythe.SoulHarvestAbility;
import me.mykindos.betterpvp.champions.item.thornfang.Thornfang;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Legendary weapons and the abilities that listen for their use.
 */
public final class LegendsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<BaseItem> items;
    private final MeridianScepter meridianScepter;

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
        this.listeners = List.of(giantsBroadsword, cascadeAbility, soulHarvestAbility);
        this.meridianScepter = meridianScepter;
        this.items = List.of(alligatorsTooth, bloomrot, corebrand, giantsBroadsword, hyperAxe, ivybolt, magneticMaul,
                meridianScepter, mjolnir, rake, scytheOfTheFallenLord, thornfang, thunderclapAegis, windBlade);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    /** The scepter moves its beams and healing novas each tick. */
    @Override
    public Collection<Object> tickers() {
        return List.of(meridianScepter);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return items.stream().filter(Reloadable.class::isInstance).map(Reloadable.class::cast).toList();
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .items(items.toArray(BaseItem[]::new))
                .build();
    }

}
