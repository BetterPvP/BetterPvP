package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;

import java.util.Collection;
import java.util.List;

/**
 * Role armour, plain and reinforced.
 */
public final class ArmorFeature implements Feature {

    private final List<BaseItem> items;

    @Inject
    ArmorFeature(AssassinHelmet assassinHelmet,
            AssassinChestplate assassinChestplate,
            AssassinLeggings assassinLeggings,
            AssassinBoots assassinBoots,
            BruteHelmet bruteHelmet,
            BruteChestplate bruteChestplate,
            BruteLeggings bruteLeggings,
            BruteBoots bruteBoots,
            KnightHelmet knightHelmet,
            KnightChestplate knightChestplate,
            KnightLeggings knightLeggings,
            KnightBoots knightBoots,
            MageHelmet mageHelmet,
            MageChestplate mageChestplate,
            MageLeggings mageLeggings,
            MageBoots mageBoots,
            RangerHelmet rangerHelmet,
            RangerChestplate rangerChestplate,
            RangerLeggings rangerLeggings,
            RangerBoots rangerBoots,
            WarlockHelmet warlockHelmet,
            WarlockChestplate warlockChestplate,
            WarlockLeggings warlockLeggings,
            WarlockBoots warlockBoots,
            ReinforcedAssassinHelmet reinforcedAssassinHelmet,
            ReinforcedAssassinChestplate reinforcedAssassinChestplate,
            ReinforcedAssassinLeggings reinforcedAssassinLeggings,
            ReinforcedAssassinBoots reinforcedAssassinBoots,
            ReinforcedBruteHelmet reinforcedBruteHelmet,
            ReinforcedBruteChestplate reinforcedBruteChestplate,
            ReinforcedBruteLeggings reinforcedBruteLeggings,
            ReinforcedBruteBoots reinforcedBruteBoots,
            ReinforcedKnightHelmet reinforcedKnightHelmet,
            ReinforcedKnightChestplate reinforcedKnightChestplate,
            ReinforcedKnightLeggings reinforcedKnightLeggings,
            ReinforcedKnightBoots reinforcedKnightBoots,
            ReinforcedMageHelmet reinforcedMageHelmet,
            ReinforcedMageChestplate reinforcedMageChestplate,
            ReinforcedMageLeggings reinforcedMageLeggings,
            ReinforcedMageBoots reinforcedMageBoots,
            ReinforcedRangerHelmet reinforcedRangerHelmet,
            ReinforcedRangerChestplate reinforcedRangerChestplate,
            ReinforcedRangerLeggings reinforcedRangerLeggings,
            ReinforcedRangerBoots reinforcedRangerBoots,
            ReinforcedWarlockHelmet reinforcedWarlockHelmet,
            ReinforcedWarlockChestplate reinforcedWarlockChestplate,
            ReinforcedWarlockLeggings reinforcedWarlockLeggings,
            ReinforcedWarlockBoots reinforcedWarlockBoots) {
        this.items = List.of(assassinHelmet, assassinChestplate, assassinLeggings, assassinBoots, bruteHelmet,
                bruteChestplate, bruteLeggings, bruteBoots, knightHelmet, knightChestplate, knightLeggings, knightBoots,
                mageHelmet, mageChestplate, mageLeggings, mageBoots, rangerHelmet, rangerChestplate, rangerLeggings,
                rangerBoots, warlockHelmet, warlockChestplate, warlockLeggings, warlockBoots, reinforcedAssassinHelmet,
                reinforcedAssassinChestplate, reinforcedAssassinLeggings, reinforcedAssassinBoots,
                reinforcedBruteHelmet, reinforcedBruteChestplate, reinforcedBruteLeggings, reinforcedBruteBoots,
                reinforcedKnightHelmet, reinforcedKnightChestplate, reinforcedKnightLeggings, reinforcedKnightBoots,
                reinforcedMageHelmet, reinforcedMageChestplate, reinforcedMageLeggings, reinforcedMageBoots,
                reinforcedRangerHelmet, reinforcedRangerChestplate, reinforcedRangerLeggings, reinforcedRangerBoots,
                reinforcedWarlockHelmet, reinforcedWarlockChestplate, reinforcedWarlockLeggings,
                reinforcedWarlockBoots);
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
