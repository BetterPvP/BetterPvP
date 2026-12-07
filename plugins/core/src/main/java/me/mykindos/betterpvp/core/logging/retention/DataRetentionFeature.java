package me.mykindos.betterpvp.core.logging.retention;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Deletes world logs, logs, activity snapshots and months of the item trail once they are past their retention.
 */
public final class DataRetentionFeature implements Feature {

    private final DataRetention retention;

    @Inject
    DataRetentionFeature(DataRetention retention) {
        this.retention = retention;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(retention);
    }

    @Override
    public void disable() {
        retention.stop();
    }
}
