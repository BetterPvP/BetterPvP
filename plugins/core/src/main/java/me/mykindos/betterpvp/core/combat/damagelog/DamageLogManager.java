package me.mykindos.betterpvp.core.combat.damagelog;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collector;
import java.util.stream.Collectors;

@Singleton
public class DamageLogManager extends Manager<String, ConcurrentLinkedDeque<DamageLog>> {

    private static final Collector<DamageLog, ?, Map<String, List<DamageLog>>> SUMMARY_COLLECTOR =
            Collectors.groupingBy(log -> log.getDamager() != null
                    ? log.getDamager().getName()
                    : log.getDamageCause().getDisplayName());
    
    @Inject
    DamageLogManager() {
    }

    public void add(Entity damagee, DamageLog damageLog) {
        ConcurrentLinkedDeque<DamageLog> logs = objects.computeIfAbsent(damagee.getUniqueId().toString(), k -> new ConcurrentLinkedDeque<>());
        logs.add(damageLog);
    }

    @Override
    public Optional<ConcurrentLinkedDeque<DamageLog>> getObject(String identifier) {
        return Optional.ofNullable(getFreshLogQueue(identifier));
    }

    @Override
    public Optional<ConcurrentLinkedDeque<DamageLog>> getObject(UUID identifier) {
        return getObject(identifier.toString());
    }

    public DamageLog getLastDamage(LivingEntity damagee) {
        ConcurrentLinkedDeque<DamageLog> logQueue = getFreshLogQueue(damagee.getUniqueId().toString());
        if (logQueue == null || logQueue.isEmpty()) {
            return null;
        } else {
            return logQueue.peekLast();
        }
    }

    /**
     * Gets the latest damage logs for the given damagee.
     * If a damage log includes a damager (e.g. a player), the log will be immediately returned.
     * Otherwise it will return the first log that does not include a damager.
     *
     * @param damagee The damagee to get the log for.
     * @return The damage log for the given damagee.
     */
    public DamageLog getLastDamager(LivingEntity damagee) {
        ConcurrentLinkedDeque<DamageLog> logQueue = getFreshLogQueue(damagee.getUniqueId().toString());
        if (logQueue != null) {
            Iterator<DamageLog> iterator = logQueue.descendingIterator();
            DamageLog nonDamagerLog = null;
            while (iterator.hasNext()) {
                DamageLog log = iterator.next();
                if (log.getDamager() != null) {
                    return log;
                } else {
                    if (nonDamagerLog == null) {
                        nonDamagerLog = log;
                    }
                }
            }
            return nonDamagerLog;
        }
        return null;
    }

    public List<KeyValue<String, Double>> getDamageBreakdown(LivingEntity damagee) {
        List<KeyValue<String, Double>> breakdown = new ArrayList<>();
        ConcurrentLinkedDeque<DamageLog> logQueue = getFreshLogQueue(damagee.getUniqueId().toString());
        if (logQueue != null) {
            var collector = Collectors.groupingBy(log -> log.getDamager() != null ? UtilFormat.stripColor(log.getDamager().getName()) : "Other",
                    Collectors.summingDouble(DamageLog::getDamage));
            logQueue.stream().collect(collector).forEach((key, value) -> breakdown.add(new KeyValue<>(key, value)));
        }

        breakdown.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        return breakdown;
    }

    public void showDamageSummary(long now, Player player, Player viewer, final ConcurrentLinkedDeque<DamageLog> logQueue) {
        final TextComponent.Builder component = Component.empty().toBuilder();
        if (logQueue == null || logQueue.isEmpty()) {
            component.append(Translations.component("core.damage.summary.none"));
        } else {
            component.append(Translations.component("core.damage.summary.header",
                    Component.text(player.getName(), NamedTextColor.YELLOW)));

            logQueue.stream().collect(SUMMARY_COLLECTOR).forEach((source, logs) -> {
                String cause = logs.getFirst().getDamageCause().getDisplayName();
                final double damage = logs.stream().mapToDouble(DamageLog::getDamage).sum();
                final double timePrior = logs.stream()
                        .mapToDouble(DamageLog::getTime)
                        .map(then -> (now - then) / 1000.0)
                        .min()
                        .orElse(0);

                final TextComponent.Builder builder = Component.empty().toBuilder()
                        .appendNewline()
                        .append(Component.text("\u25CF", NamedTextColor.DARK_GREEN))
                        .appendSpace()
                        .append(Translations.keyOrText(source).color(NamedTextColor.YELLOW))
                        .appendSpace()
                        .append(Component.text("[", NamedTextColor.GRAY))
                        .append(Component.text(UtilFormat.formatNumber(damage, 1), NamedTextColor.YELLOW))
                        .append(Component.text("]", NamedTextColor.GRAY))
                        .appendSpace();

                // If the cause and the source are different, append the reason
                if (!cause.equalsIgnoreCase(source)) {
                    // Get the reason from the log with the highest damage
                    final Optional<String> reasonOpt = logs.stream()
                            .max(Comparator.comparingDouble(DamageLog::getDamage))
                            .map(log -> String.join(", ", log.getReason()))
                            .map(reason -> reason.isEmpty() ? cause.replace("Entity ", "") : reason);

                    reasonOpt.ifPresent(reason -> builder.append(Component.text("[", NamedTextColor.GRAY))
                            .append(Component.text(reason, NamedTextColor.GREEN))
                            .append(Component.text("]", NamedTextColor.GRAY))
                            .appendSpace());
                }

                builder.append(Component.text("[", NamedTextColor.GRAY))
                        .append(Translations.component("core.damage.summary.seconds_prior",
                                Component.text(String.format("%.1f", timePrior))).color(NamedTextColor.GREEN))
                        .append(Component.text("]", NamedTextColor.GRAY))
                        .appendSpace();

                component.append(builder.build());
            });
        }

        UtilMessage.message(viewer, "core.prefix.damage", component.build());
    }

    private ConcurrentLinkedDeque<DamageLog> getFreshLogQueue(String identifier) {
        ConcurrentLinkedDeque<DamageLog> logs = objects.get(identifier);
        if (logs == null) {
            return null;
        }

        pruneExpiredLogs(identifier, logs);
        return logs.isEmpty() ? null : logs;
    }

    private void pruneExpiredLogs(String identifier, ConcurrentLinkedDeque<DamageLog> logs) {
        final long now = System.currentTimeMillis();
        logs.removeIf(log -> log.getExpiry() <= now);

        if (logs.isEmpty()) {
            objects.remove(identifier, logs);
        }
    }
}
