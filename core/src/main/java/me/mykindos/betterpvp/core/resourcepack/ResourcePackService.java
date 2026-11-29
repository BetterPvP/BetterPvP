package me.mykindos.betterpvp.core.resourcepack;

import com.google.inject.Inject;
import me.mykindos.betterpvp.core.config.TypedConfig;
import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.utilities.UtilServer;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the release this server's channel serves. {@link #reload()} reads the newest one and calls
 * {@link PackReleaseChangedEvent} when it differs from the one held. A server whose database has no release, such as
 * one started from scratch, reads it from the pack server instead.
 */
@CustomLog
@Singleton
public class ResourcePackService {

    private final TypedConfig<ResourcePackConfig> resourcePackConfig;

    private final Core core;
    private final PackReleaseStore store;
    private final PackServerReleaseStore packServer;
    private final AtomicReference<PackRelease> current = new AtomicReference<>();

    @Inject
    public ResourcePackService(Core core, PackReleaseStore store, PackServerReleaseStore packServer, TypedConfig<ResourcePackConfig> resourcePackConfig) {
        this.resourcePackConfig = resourcePackConfig;
        this.core = core;
        this.store = store;
        this.packServer = packServer;
    }

    public Optional<PackRelease> current() {
        return Optional.ofNullable(current.get());
    }

    public void reload() {
        UtilServer.runTaskAsync(core, () -> {
            final Optional<PackRelease> latest;
            try {
                latest = store.latest(resourcePackConfig.get().getChannel()).or(() -> packServer.latest(resourcePackConfig.get().getChannel()));
            } catch (Exception ex) {
                log.error("Could not read the {} resource pack release", resourcePackConfig.get().getChannel(), ex).submit();
                return;
            }
            if (latest.isEmpty()) {
                log.warn("Channel {} has no resource pack release, so no packs are sent", resourcePackConfig.get().getChannel()).submit();
                return;
            }
            final PackRelease release = latest.get();
            final PackRelease previous = current.getAndSet(release);
            if (previous != null && previous.getVersion().equals(release.getVersion())) {
                return;
            }
            log.info("Serving resource pack release {} of {}", release.getVersion(), resourcePackConfig.get().getChannel()).submit();
            UtilServer.runTask(core, () -> UtilServer.callEvent(new PackReleaseChangedEvent(previous, release)));
        });
    }

    public String getChannel() {
        return resourcePackConfig.get().getChannel();
    }

}
