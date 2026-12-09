package me.mykindos.betterpvp.core.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.content.manifest.CoreManifestContributor;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Publishes the game's manifest on boot and reloads what the admin console publishes.
 */
public final class ContentFeature implements Feature {

    private final ContentPublishListener publishListener;
    private final ManifestPublisher manifestPublisher;
    private final CoreManifestContributor manifestContributor;
    private final PurityReforgeBiasRegistry purityBiases;

    @Inject
    ContentFeature(ContentPublishListener publishListener, ManifestPublisher manifestPublisher,
                   CoreManifestContributor manifestContributor, PurityReforgeBiasRegistry purityBiases) {
        this.publishListener = publishListener;
        this.manifestPublisher = manifestPublisher;
        this.manifestContributor = manifestContributor;
        this.purityBiases = purityBiases;
    }

    /** The purity biases are read from the database once here, and again when the admin console publishes them. */
    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(purityBiases);
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(publishListener, manifestPublisher, manifestContributor);
    }
}
