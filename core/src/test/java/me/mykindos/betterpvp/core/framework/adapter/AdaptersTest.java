package me.mykindos.betterpvp.core.framework.adapter;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AdaptersTest {

    /** FeatureRegistry builds a gated feature, so the adapter scan asking Guice for it would build a second copy. */
    @Test
    void theAdapterScanLeavesFeaturesToTheFeatureRegistry() {
        final BPvPPlugin plugin = mock(BPvPPlugin.class);
        new Adapters(plugin, new RoleGate(ServerRole.CAMP)).loadAdapters(List.of(GatedFeature.class));
        verify(plugin, never()).getInjector();
    }

    @PluginAdapter("ModelEngine")
    static final class GatedFeature implements Feature {
    }
}
