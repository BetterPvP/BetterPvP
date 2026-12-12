package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.tips.Tip;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.foreignSingletonCopies;
import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.modulesNotInstalled;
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

    @Test
    void everyListenerTickerAndCommandBelongsToAFeature() {
        final Set<String> unbound = unboundHandlers("me.mykindos.betterpvp.champions", Skill.class, Tip.class);
        unbound.removeAll(BUILT_BY_ITEMS);
        // Test doubles nested in a test class, such as a skill subclass a test builds by hand
        unbound.removeIf(name -> name.contains("$") && name.substring(0, name.indexOf('$')).endsWith("Test"));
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

    @Test
    void everyModuleIsInstalled() {
        // A skill module left out of ChampionsModule's includes compiles, but its skills never load
        assertEquals(Set.of(), modulesNotInstalled(ChampionsComponent.class, Set.of()),
                "A Dagger module nothing includes");
    }

    @Test
    void noSingletonOfAnotherPluginIsCopied() {
        assertEquals(Set.of(), foreignSingletonCopies(ChampionsComponent.class),
                "Injected but not offered by a component dependency, so this component builds its own copy");
    }

}
