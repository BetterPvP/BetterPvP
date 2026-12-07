package me.mykindos.betterpvp.core.logging.retention;

import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * How long logs and history are kept, and how gently they are deleted, from the {@code retention} section of
 * {@code config.yml}.
 */
@Value
public class RetentionConfig {

    int worldLogDays;
    int logDays;
    int actionLogDays;
    int activitySnapshotDays;
    /** Whole months of the item trail kept before the current one. */
    int itemEventMonths;
    int batchSize;
    int pauseMillis;

    public static RetentionConfig read(ExtendedYamlConfiguration config) {
        return new RetentionConfig(
                config.getOrSaveInt("retention.world-logs-days", 7),
                config.getOrSaveInt("retention.logs-days", 7),
                config.getOrSaveInt("retention.action-logs-days", 90),
                config.getOrSaveInt("retention.activity-snapshots-days", 30),
                config.getOrSaveInt("retention.item-events-months", 6),
                config.getOrSaveInt("retention.batch-size", 5000),
                config.getOrSaveInt("retention.pause-millis", 500));
    }

}
