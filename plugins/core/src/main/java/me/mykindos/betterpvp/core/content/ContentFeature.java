package me.mykindos.betterpvp.core.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.content.manifest.CoreManifestContributor;
import me.mykindos.betterpvp.core.content.manifest.ManifestPublisher;
import me.mykindos.betterpvp.core.framework.feature.Feature;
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

    @Inject
    ContentFeature(ContentPublishListener publishListener, ManifestPublisher manifestPublisher,
                   CoreManifestContributor manifestContributor) {
        this.publishListener = publishListener;
        this.manifestPublisher = manifestPublisher;
        this.manifestContributor = manifestContributor;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(publishListener, manifestPublisher, manifestContributor);
    }
}
