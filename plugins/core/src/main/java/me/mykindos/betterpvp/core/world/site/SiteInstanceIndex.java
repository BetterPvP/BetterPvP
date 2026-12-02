package me.mykindos.betterpvp.core.world.site;

import lombok.CustomLog;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * The live instances this server holds, and the lookups over them. {@link SiteInstances} owns one and shares it with
 * the parts that open and retire instances.
 */
@CustomLog
final class SiteInstanceIndex {

    private final Map<UUID, SiteInstance> instances = new ConcurrentHashMap<>();

    void put(@NotNull SiteInstance instance) {
        instances.put(instance.getId(), instance);
    }

    void remove(@NotNull UUID id) {
        instances.remove(id);
    }

    @NotNull Optional<SiteInstance> find(@NotNull UUID id) {
        return Optional.ofNullable(instances.get(id));
    }

    @NotNull Optional<SiteInstance> byWorld(@NotNull String worldName) {
        return instances.values().stream().filter(instance -> instance.getWorldName().equals(worldName)).findFirst();
    }

    @NotNull Optional<SiteInstance> byOccupant(@NotNull UUID player) {
        return instances.values().stream().filter(instance -> instance.getOccupants().contains(player)).findFirst();
    }

    @NotNull Collection<SiteInstance> all() {
        return instances.values();
    }

    @NotNull List<SiteInstance> forKey(@NotNull SiteKey key) {
        return instances.values().stream().filter(instance -> instance.getKey().equals(key)).toList();
    }

    @NotNull List<SiteInstance> matchIdPrefix(@NotNull String prefix) {
        final String lower = prefix.toLowerCase(Locale.ROOT);
        return instances.values().stream()
                .filter(instance -> instance.getId().toString().toLowerCase(Locale.ROOT).startsWith(lower))
                .toList();
    }

    /**
     * Puts an instance back in the state it was usable in when the step that left it in between fails, so it is not
     * stranded and a party is not sent to a second instance over the same world. An instance this index has dropped
     * keeps whatever state it has.
     */
    <T> @NotNull BiConsumer<T, Throwable> restoreOnFailure(@NotNull SiteInstance instance,
                                                           @NotNull SiteInstance.State usable, @NotNull String step) {
        return (unused, ex) -> {
            if (ex != null && instances.containsKey(instance.getId())) {
                instance.setState(usable);
                log.error("Could not {} site instance {} ({}), it stays {}", step, instance.getId(), instance.getKey(),
                        usable, ex).submit();
            }
        };
    }
}
