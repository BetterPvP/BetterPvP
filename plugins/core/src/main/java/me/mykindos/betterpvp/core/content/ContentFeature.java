package me.mykindos.betterpvp.core.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.content.manifest.CoreManifestContributor;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;

/**
 * Publishes the game's manifest on boot and reloads what the admin console publishes.
 */
public final class ContentFeature extends BaseFeature {

    @Inject
    ContentFeature(ContentPublishListener publishListener, ManifestPublisher manifestPublisher,
                   CoreManifestContributor manifestContributor, PurityReforgeBiasRegistry purityBiases) {
        // The purity biases are read from the database once here, and again when the admin console publishes them.
        reload(purityBiases);
        listen(publishListener, manifestPublisher, manifestContributor);
    }
}
