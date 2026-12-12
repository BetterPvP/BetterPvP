package me.mykindos.betterpvp.core.client.stats;

import com.google.common.base.Preconditions;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementCompletionsConcurrentHashMap;
import me.mykindos.betterpvp.core.client.stats.events.IStatMapListener;
import me.mykindos.betterpvp.core.client.stats.events.StatPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.stats.events.WrapStatEvent;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.server.Period;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.Unique;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@CustomLog
public class StatContainer implements Unique, IStatMapListener {

    @Getter
    private final Client client;

    @Getter
    private final StatConcurrentHashMap stats = new StatConcurrentHashMap();

    @Getter
    private final AchievementCompletionsConcurrentHashMap achievementCompletions = new AchievementCompletionsConcurrentHashMap();
    /** How much each stat has grown since it was last saved, guarded by this container. */
    private final Map<IStat, Long> unsaved = new HashMap<>();

    public StatContainer(Client client) {
        this.client = client;
        this.stats.registerListener(this);
    }

    @Override
    public UUID getUniqueId() {
        return client.getUniqueId();
    }

    @NotNull
    public Long getProperty(StatFilterType type, @Nullable Period period, IStat stat) {
        return Optional.ofNullable(stats.get(type, period, stat)).orElse(0L);
    }

    public void incrementStat(@NotNull IStat stat, double amount) {
        incrementStat(stat, IStat.getLongValueOfDouble(amount));
    }

    public void incrementStat(@Nullable IStat stat, long amount) {
       if (stat == null) {
           log.warn("Attempted to save a null stat").submit();
           return;
       }
       Preconditions.checkArgument(stat.isSavable(), "Stat %s must be savable to increment", stat.getQualifiedName());
       synchronized (this) {
           final WrapStatEvent wrapStatEvent = UtilServer.callEvent(new WrapStatEvent(getUniqueId(), stat));
           final IStat wrappedStat = wrapStatEvent.getStat();
           unsaved.merge(wrappedStat, amount, Long::sum);
           this.getStats().increase(Core.getCurrentRealm(), wrappedStat, amount);
       }
    }

    /** Hands over what has grown since the last save, to be added to the stored totals. */
    public synchronized Map<IStat, Long> takeUnsaved() {
        final Map<IStat, Long> taken = Map.copyOf(unsaved);
        unsaved.clear();
        return taken;
    }

    /** Takes back gains that {@link #takeUnsaved} handed over and that could not be written. */
    public synchronized void giveBack(Map<IStat, Long> grown) {
        grown.forEach((stat, amount) -> unsaved.merge(stat, amount, Long::sum));
    }

    /** Takes stored totals read again from the database, keeping what this server has added and not saved. */
    public synchronized void refresh(StatConcurrentHashMap stored) {
        stats.copyFrom(stored);
        unsaved.forEach((stat, amount) -> stats.increase(Core.getCurrentRealm(), stat, amount));
    }

    @Override
    public void onMapValueChanged(IStat stat, Long newValue, @Nullable Long oldValue) {
        try {
            UtilServer.runTaskAsync(JavaPlugin.getPlugin(Core.class), () -> {
                final StatPropertyUpdateEvent event = new StatPropertyUpdateEvent(this, stat, newValue, oldValue);
                event.callEvent();
                // NOTE: do NOT remove from the unsaved stats here based on cancellation.
                // Removing changedStats entries asynchronously is racy — processStatUpdates can
                // run between the synchronous add (in incrementStat) and this async remove,
                // and it can also remove entries added by a later incrementStat call for the
                // same stat. The stats feature-flag is enforced at save time in ClientSQLLayer.
            });
        } catch (Exception e) {
            log.error("Exception on map value change {}", stat, e).submit();
        }
    }
}
