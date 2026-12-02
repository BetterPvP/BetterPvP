package me.mykindos.betterpvp.core.framework.feature.copycheck;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.item.BaseItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.itemFeaturesNotOnEveryRole;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The check every plugin runs against its features: a feature that registers items must run on every role, because
 * players carry items between servers.
 */
@DisplayName("The item feature roles check")
class ItemFeatureRolesCheckTest {

    abstract static class Key extends BaseItem {

        private Key() {
            super("Key", null, null, null);
        }
    }

    @RunsOn(ServerRole.EVENT)
    static final class EventOnlyItems implements Feature {

        @Inject
        EventOnlyItems(Key key) {
        }
    }

    @RunsOn(ServerRole.ALL)
    static final class EverywhereItems implements Feature {

        @Inject
        EverywhereItems(Key key) {
        }
    }

    @RunsOn(ServerRole.EVENT)
    static final class EventOnlyListeners implements Feature {

        @Inject
        EventOnlyListeners() {
        }
    }

    @Test
    @DisplayName("reports a role-gated feature that registers items, and nothing else")
    void reportsTheGatedItemFeature() {
        assertEquals(Set.of("EventOnlyItems (not on SPAWN)"),
                itemFeaturesNotOnEveryRole(List.of(EventOnlyItems.class, EverywhereItems.class, EventOnlyListeners.class)));
    }

}
