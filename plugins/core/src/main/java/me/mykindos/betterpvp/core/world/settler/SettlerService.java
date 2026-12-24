package me.mykindos.betterpvp.core.world.settler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Every change to a roster, checked against its site's caps: settlers joining, leaving, and being given a place to
 * work or taken off it. Each change asks the site's {@link SettlerSite} for its roster and fires an event for whatever
 * shows it in the world.
 */
@Singleton
public class SettlerService {

    /** How long a departure is remembered, for anything that looks back at who left. */
    private static final long DEPARTURES_KEPT_MILLIS = 7L * 24 * 60 * 60 * 1000;

    private final LongSupplier clock;
    private final Map<String, SettlerSite> sites = new HashMap<>();

    @Inject
    public SettlerService() {
        this(System::currentTimeMillis);
    }

    SettlerService(@NotNull LongSupplier clock) {
        this.clock = clock;
    }

    /** Lets every instance of the site {@code siteId} have settlers. */
    public void register(@NotNull String siteId, @NotNull SettlerSite site) {
        sites.put(siteId, site);
    }

    /** What the owner of {@code key}'s site supplies, if settlers can live there. */
    public @NotNull Optional<SettlerSite> site(@NotNull SiteKey key) {
        return Optional.ofNullable(sites.get(key.getSiteId()));
    }

    public @NotNull Optional<Roster> roster(@NotNull SiteKey key) {
        return Optional.ofNullable(sites.get(key.getSiteId())).flatMap(site -> site.roster(key));
    }

    /** How many settlers {@code key} can have in all, or 0 where settlers cannot live. */
    public int populationCap(@NotNull SiteKey key) {
        final SettlerSite site = sites.get(key.getSiteId());
        return site == null ? 0 : site.populationCap(key);
    }

    /** How many of the settlers at {@code key} can be Workers, or 0 where settlers cannot live. */
    public int workerCap(@NotNull SiteKey key) {
        final SettlerSite site = sites.get(key.getSiteId());
        return site == null ? 0 : site.workerCap(key);
    }

    /** Why {@code key} cannot take in one more settler of {@code kind}, or null when it can. */
    public @Nullable SettlerResult refusal(@NotNull SiteKey key, @NotNull SettlerKind kind) {
        final Roster roster = roster(key).orElse(null);
        if (roster == null) {
            return SettlerResult.refused("core.settler.not_loaded");
        }
        if (roster.size() >= populationCap(key)) {
            return SettlerResult.refused("core.settler.population_full", Component.text(populationCap(key)));
        }
        if (kind == SettlerKind.WORKER && roster.workers() >= workerCap(key)) {
            return SettlerResult.refused("core.settler.workers_full", Component.text(workerCap(key)));
        }
        return null;
    }

    /** Adds {@code settler} to the roster of {@code key} if there is room for one more. */
    public @NotNull SettlerResult grant(@NotNull SiteKey key, @NotNull Settler settler) {
        final SettlerSite site = sites.get(key.getSiteId());
        final Roster roster = site == null ? null : site.roster(key).orElse(null);
        if (roster == null) {
            return SettlerResult.refused("core.settler.not_loaded");
        }
        if (roster.find(settler.getId()).isPresent()) {
            return SettlerResult.refused("core.settler.already_granted");
        }
        final SettlerResult refusal = refusal(key, settler.getKind());
        if (refusal != null) {
            return refusal;
        }

        settler.setAssignment(null);
        settler.setJoinedAt(clock.getAsLong());
        roster.getSettlers().add(settler);
        site.changed(key);
        UtilServer.callEvent(new SettlerJoinedEvent(key, settler));
        return SettlerResult.done(settler);
    }

    /** Sends a settler away for good, unless it is on a job that is still running. */
    public @NotNull SettlerResult dismiss(@NotNull SiteKey key, @NotNull UUID settlerId) {
        final SettlerSite site = sites.get(key.getSiteId());
        final Settler settler = roster(key).flatMap(roster -> roster.find(settlerId)).orElse(null);
        if (settler != null && site.jobRunning(key, settler)) {
            return SettlerResult.refused("core.settler.job_running");
        }
        return remove(key, settlerId);
    }

    /** Takes a settler off the roster for good, whatever it is doing. */
    public @NotNull SettlerResult remove(@NotNull SiteKey key, @NotNull UUID settlerId) {
        final SettlerSite site = sites.get(key.getSiteId());
        final Roster roster = site == null ? null : site.roster(key).orElse(null);
        if (roster == null) {
            return SettlerResult.refused("core.settler.not_loaded");
        }
        final Settler settler = roster.find(settlerId).orElse(null);
        if (settler == null) {
            return SettlerResult.refused("core.settler.not_found");
        }

        final long now = clock.getAsLong();
        roster.getSettlers().remove(settler);
        roster.getDepartures().removeIf(departure -> now - departure.getAt() > DEPARTURES_KEPT_MILLIS);
        roster.getDepartures().add(new SettlerDeparture(settler.getName(), settler.getRarity(), now));
        site.changed(key);
        UtilServer.callEvent(new SettlerLeftEvent(key, settler));
        return SettlerResult.done(settler);
    }

    /** Puts a Worker to work at {@code workplace}, the id of the structure whose job it is on. */
    public @NotNull SettlerResult assign(@NotNull SiteKey key, @NotNull UUID settlerId, @NotNull String workplace) {
        final SettlerSite site = sites.get(key.getSiteId());
        final Roster roster = site == null ? null : site.roster(key).orElse(null);
        if (roster == null) {
            return SettlerResult.refused("core.settler.not_loaded");
        }
        final Settler settler = roster.find(settlerId).orElse(null);
        if (settler == null) {
            return SettlerResult.refused("core.settler.not_found");
        }
        if (!settler.isWorker()) {
            return SettlerResult.refused("core.settler.crew.not_worker");
        }
        if (settler.getAssignment() != null && !settler.getAssignment().equals(workplace)
                && site.jobRunning(key, settler)) {
            return SettlerResult.refused("core.settler.job_running");
        }

        final String previous = settler.getAssignment();
        if (Objects.equals(previous, workplace)) {
            return SettlerResult.done(settler);
        }
        settler.setAssignment(workplace);
        site.changed(key);
        UtilServer.callEvent(new SettlerAssignedEvent(key, settler, previous));
        return SettlerResult.done(settler);
    }

    /** {@link #unassign(SiteKey, UUID)} for {@code player}, if the site allows them to. */
    public @NotNull SettlerResult unassign(@NotNull Player player, @NotNull SiteKey key, @NotNull UUID settlerId) {
        return allows(player, key, SettlerAction.ASSIGN) ? unassign(key, settlerId) : notAllowed();
    }

    /** {@link #dismiss(SiteKey, UUID)} for {@code player}, if the site allows them to. */
    public @NotNull SettlerResult dismiss(@NotNull Player player, @NotNull SiteKey key, @NotNull UUID settlerId) {
        return allows(player, key, SettlerAction.DISMISS) ? dismiss(key, settlerId) : notAllowed();
    }

    /** Whether {@code player} may take {@code action} at {@code key}. Unknown sites are left to refuse as not loaded. */
    private boolean allows(@NotNull Player player, @NotNull SiteKey key, @NotNull SettlerAction action) {
        final SettlerSite site = sites.get(key.getSiteId());
        return site == null || site.allows(player, key, action);
    }

    private static @NotNull SettlerResult notAllowed() {
        return SettlerResult.refused("core.settler.not_allowed");
    }

    /** Takes a settler off whatever it works at, leaving it idle. */
    public @NotNull SettlerResult unassign(@NotNull SiteKey key, @NotNull UUID settlerId) {
        final SettlerSite site = sites.get(key.getSiteId());
        final Roster roster = site == null ? null : site.roster(key).orElse(null);
        if (roster == null) {
            return SettlerResult.refused("core.settler.not_loaded");
        }
        final Settler settler = roster.find(settlerId).orElse(null);
        if (settler == null) {
            return SettlerResult.refused("core.settler.not_found");
        }

        final String previous = settler.getAssignment();
        if (previous == null) {
            return SettlerResult.done(settler);
        }
        if (site.jobRunning(key, settler)) {
            return SettlerResult.refused("core.settler.job_running");
        }
        settler.setAssignment(null);
        site.changed(key);
        UtilServer.callEvent(new SettlerAssignedEvent(key, settler, previous));
        return SettlerResult.done(settler);
    }
}
