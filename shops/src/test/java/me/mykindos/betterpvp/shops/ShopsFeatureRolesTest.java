package me.mykindos.betterpvp.shops;

import dagger.multibindings.ClassKey;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionHouseFeature;
import me.mykindos.betterpvp.shops.npc.ShopkeeperNpcFeature;
import me.mykindos.betterpvp.shops.shops.ShopsFeature;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The servers each Shops feature runs on. Changing where a feature runs changes this table.
 */
class ShopsFeatureRolesTest {

    private static final Set<Class<?>> FEATURES = Set.of(ShopsFeature.class, AuctionHouseFeature.class, ShopkeeperNpcFeature.class);
    private static final Set<String> ALL = Set.of("AuctionHouseFeature", "ShopkeeperNpcFeature", "ShopsFeature");

    @Test
    void tableCoversEveryFeatureInTheModule() {
        final Set<String> bound = new TreeSet<>();
        for (Method method : ShopsModule.class.getDeclaredMethods()) {
            final ClassKey key = method.getAnnotation(ClassKey.class);
            if (key != null) {
                bound.add(key.value().getSimpleName());
            }
        }
        assertEquals(ALL, bound);
    }

    @Test
    void featuresPerRole() {
        final Map<ServerRole, Set<String>> expected = new EnumMap<>(ServerRole.class);
        expected.put(ServerRole.SPAWN, ALL);
        expected.put(ServerRole.RESOURCE, ALL);
        expected.put(ServerRole.CAMP, ALL);
        expected.put(ServerRole.DUNGEON, ALL);
        expected.put(ServerRole.EVENT, ALL);
        expected.put(ServerRole.ALL, ALL);

        final Map<ServerRole, Set<String>> actual = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            final RoleGate gate = new RoleGate(role);
            final Set<String> running = new TreeSet<>();
            for (Class<?> feature : FEATURES) {
                if (gate.allows(feature)) {
                    running.add(feature.getSimpleName());
                }
            }
            actual.put(role, running);
        }

        assertEquals(expected, actual);
    }

}
