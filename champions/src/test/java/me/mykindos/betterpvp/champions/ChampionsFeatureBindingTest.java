package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.unboundHandlers;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every class that handles events, ticks or is a command must be reachable from a feature's constructor,
 * or it would never be registered.
 */
class ChampionsFeatureBindingTest {

    // Their item builds them by hand and they register their own listeners
    private static final Set<String> BUILT_BY_ITEMS = Set.of(
            "me.mykindos.betterpvp.champions.item.ability.FeatherFeetAbility",
            "me.mykindos.betterpvp.champions.item.ability.LifestealAbility",
            "me.mykindos.betterpvp.champions.item.ability.PortableClassAbility",
            "me.mykindos.betterpvp.champions.item.ability.ReverseKnockbackAbility",
            "me.mykindos.betterpvp.champions.item.ability.VineSnareAbility",
            "me.mykindos.betterpvp.champions.item.ability.WaterDamageAbility",
            "me.mykindos.betterpvp.champions.item.thornfang.HuntersBrand",
            "me.mykindos.betterpvp.champions.item.thornfang.Needlegrasp",
            "me.mykindos.betterpvp.champions.item.thornfang.Vipersprint");

    // The Guice skill injector builds these
    private static final Set<String> GUICE_SKILLS = Set.of(
            "me.mykindos.betterpvp.champions.champions.skills.skills.global.",
            "me.mykindos.betterpvp.champions.champions.skills.skills.mage.",
            "me.mykindos.betterpvp.champions.champions.skills.skills.ranger.",
            "me.mykindos.betterpvp.champions.champions.skills.skills.warlock.",
            "me.mykindos.betterpvp.champions.champions.skills.traits.");

    @Test
    void everyListenerTickerAndCommandBelongsToAFeature() {
        final Set<String> unbound = unboundHandlers("me.mykindos.betterpvp.champions", Skill.class);
        unbound.removeAll(BUILT_BY_ITEMS);
        unbound.removeIf(name -> GUICE_SKILLS.stream().anyMatch(name::startsWith));
        // Deprecated skills are never loaded
        unbound.removeIf(ChampionsFeatureBindingTest::isDeprecated);
        assertEquals(Set.of(), unbound, "Not bound into any feature");
    }

    private static boolean isDeprecated(String name) {
        try {
            return Class.forName(name, false, Skill.class.getClassLoader()).isAnnotationPresent(Deprecated.class);
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

}
