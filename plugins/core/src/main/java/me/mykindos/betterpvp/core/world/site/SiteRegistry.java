package me.mykindos.betterpvp.core.world.site;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Every site the server knows about, read from {@code sites.yml}. Parsing takes a {@link ConfigurationSection}, so the
 * catalogue can be checked without a running server.
 */
@CustomLog
@Singleton
public class SiteRegistry implements Reloadable {

    private final Map<String, Site> sites = new LinkedHashMap<>();
    private final Core core;

    @Inject
    public SiteRegistry(@NotNull Core core) {
        this.core = core;
    }

    public @NotNull Optional<Site> get(@NotNull String id) {
        return Optional.ofNullable(sites.get(id.toLowerCase(Locale.ROOT)));
    }

    public @NotNull Collection<Site> all() {
        return sites.values();
    }

    @Override
    public void reload() {
        load(core.getConfig("sites"));
    }

    /**
     * Replaces the catalogue with everything under {@code root}. A site that fails to parse is skipped rather than
     * failing the load.
     */
    public void load(@NotNull ConfigurationSection root) {
        sites.clear();

        for (String id : root.getKeys(false)) {
            final ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                log.warn("Invalid site section: {}", id).submit();
                continue;
            }

            final WorldSource worldSource = worldSource(id, section.getConfigurationSection("world"));
            if (worldSource == null) {
                continue;
            }

            final TransitTiming timing = timing(section.getConfigurationSection("voyage"), TransitTiming.DEFAULT);
            sites.put(id.toLowerCase(Locale.ROOT), new Site(
                    id.toLowerCase(Locale.ROOT),
                    Component.text(section.getString("display-name", id)),
                    worldSource,
                    policy(section),
                    timing,
                    routes(section, timing),
                    Set.copyOf(section.getIntegerList("tiers")),
                    arrivalSection(section).getString("marker", ArrivalPoints.DEFAULT_MARKER),
                    arrival(arrivalSection(section))));
        }

        log.info("Loaded {} site(s)", sites.size()).submit();
    }

    private static @NotNull ArrivalDistribution arrival(@NotNull ConfigurationSection section) {
        final String point = section.getString("point");
        return point == null ? ArrivalDistribution.byName(section.getString("distribution", "random"))
                : ArrivalDistribution.fixed(point);
    }

    private @Nullable WorldSource worldSource(@NotNull String id, @Nullable ConfigurationSection world) {
        if (world == null) {
            log.warn("Site '{}' is missing a 'world' block - skipping", id).submit();
            return null;
        }

        final String adopt = world.getString("adopt");
        if (adopt != null) {
            return WorldSource.adopt(adopt);
        }

        final String empty = world.getString("empty");
        if (empty != null) {
            return WorldSource.empty(empty);
        }

        final String template = world.getString("clone");
        if (template != null) {
            return WorldSource.clone(template);
        }

        final String folder = world.getString("own");
        if (folder != null) {
            return WorldSource.own(folder, world.getString("from"));
        }

        final String slime = world.getString("slime");
        if (slime != null) {
            return WorldSource.slime(slime, world.getString("from"));
        }

        log.warn("Site '{}' has a 'world' block with no adopt, empty, clone, own or slime - skipping", id).submit();
        return null;
    }

    private @NotNull SitePolicy policy(@NotNull ConfigurationSection section) {
        return SitePolicy.builder()
                .lifecycle(enumValue(SitePolicy.Lifecycle.class, section.getString("lifecycle"), SitePolicy.Lifecycle.PERMANENT))
                .min(section.getInt("min", 0))
                .role(enumValue(ServerRole.class, section.getString("role"), ServerRole.ALL))
                .max(section.getInt("max", 0))
                .capacity(section.getInt("capacity", 0))
                .admission(admission(section.getString("admission", "open")))
                .selection(selection(section.getString("selection", "fill-first")))
                .rejoin(enumValue(SitePolicy.Rejoin.class, section.getString("rejoin"), SitePolicy.Rejoin.ANCHOR))
                .rejoinAt(enumValue(SitePolicy.RejoinAt.class, section.getString("rejoin-at"), SitePolicy.RejoinAt.SPAWN_POINT))
                .anchorable(section.getBoolean("anchorable", false))
                .dormancy(enumValue(SitePolicy.Dormancy.class, section.getString("dormancy"), SitePolicy.Dormancy.ALWAYS_LOADED))
                .dormancyGraceSeconds(section.getInt("dormancy-grace-seconds", 300))
                .fallbackSiteId(section.getString("fallback"))
                .server(section.getString("server"))
                .build();
    }

    /** Reads crossing times, taking whatever is unset from {@code fallback}. */
    private @NotNull TransitTiming timing(@Nullable ConfigurationSection voyage, @NotNull TransitTiming fallback) {
        if (voyage == null) {
            return fallback;
        }

        return new TransitTiming(
                voyage.getInt("min-seconds", fallback.getMinSeconds()),
                voyage.getInt("max-seconds", fallback.getMaxSeconds()),
                voyage.getDouble("chance", fallback.getChancePerRoll()));
    }

    /** The crossing times under {@code voyage.from}, one per site departed from. */
    private @NotNull Map<String, TransitTiming> routes(@NotNull ConfigurationSection section,
                                                       @NotNull TransitTiming fallback) {
        final Map<String, TransitTiming> routes = new HashMap<>();
        final ConfigurationSection from = section.getConfigurationSection("voyage.from");
        if (from != null) {
            for (String origin : from.getKeys(false)) {
                routes.put(origin.toLowerCase(Locale.ROOT), timing(from.getConfigurationSection(origin), fallback));
            }
        }
        return routes;
    }

    private @NotNull ConfigurationSection arrivalSection(@NotNull ConfigurationSection section) {
        final ConfigurationSection arrival = section.getConfigurationSection("arrival");
        return arrival == null ? section.createSection("arrival") : arrival;
    }

    /**
     * Resolves an admission rule by name. A name that is not registered yet is looked up again on each use, since a
     * module registers its own rules while it starts up.
     */
    private @NotNull Admission admission(@NotNull String name) {
        final Admission known = Admission.byName(name);
        if (known != null) {
            return known;
        }

        return (key, occupants, party) -> {
            final Admission resolved = Admission.byName(name);
            if (resolved == null) {
                log.warn("Site admission rule '{}' has never been registered - refusing to share instances", name).submit();
                return false;
            }
            return resolved.admits(key, occupants, party);
        };
    }

    private @NotNull Selection selection(@NotNull String name) {
        final Selection known = Selection.byName(name);
        if (known != null) {
            return known;
        }

        log.warn("Unknown site selection rule '{}' - falling back to fill-first", name).submit();
        return Selection.fillFirst();
    }

    private <E extends Enum<E>> @NotNull E enumValue(@NotNull Class<E> type, @Nullable String name, @NotNull E fallback) {
        if (name == null) {
            return fallback;
        }

        try {
            return Enum.valueOf(type, name.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException ex) {
            log.warn("Unknown {} value '{}' - falling back to {}", type.getSimpleName(), name, fallback).submit();
            return fallback;
        }
    }
}
