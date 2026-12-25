package me.mykindos.betterpvp.clans.world.camp.settler.prosperity;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandedElsewhereEvent;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.SettlerConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A camp's Prosperity: every settler is worth its rarity's value. It is worked out whenever it is asked for, and written to the
 * {@link ProsperityStore} every ten minutes by the server holding the camp's world, so the leaderboard can rank camps
 * that are not loaded.
 */
@Singleton
public class CampProsperity implements Listener {

    private final SettlerConfig config;
    private final SettlerService settlers;
    private final SiteInstances instances;
    private final ProsperityStore store;

    @Inject
    CampProsperity(@NotNull SettlerConfig config, @NotNull SettlerService settlers, @NotNull SiteInstances instances,
                   @NotNull ProsperityStore store) {
        this.config = config;
        this.settlers = settlers;
        this.instances = instances;
        this.store = store;
    }

    /** {@code key}'s Prosperity now, or 0 if its record is not loaded. */
    public int of(@NotNull SiteKey key) {
        return settlers.roster(key).map(this::of).orElse(0);
    }

    int of(@NotNull Roster roster) {
        return roster.getSettlers().stream().mapToInt(this::worth).sum();
    }

    /** What {@code key}'s Prosperity is made of now, with no factors if its record is not loaded. */
    public @NotNull ProsperityFactors factors(@NotNull SiteKey key) {
        return settlers.roster(key).map(this::factors).orElseGet(() -> new ProsperityFactors(List.of(), 0));
    }

    /** Splits {@link #of(Roster)} into what the settlers of each rarity add. */
    @NotNull ProsperityFactors factors(@NotNull Roster roster) {
        final List<ProsperityFactors.Factor> factors = new ArrayList<>();
        final Map<SettlerRarity, Integer> counts = new EnumMap<>(SettlerRarity.class);
        roster.getSettlers().forEach(settler -> counts.merge(settler.getRarity(), 1, Integer::sum));
        counts.forEach((rarity, count) -> factors.add(new ProsperityFactors.Factor(rarity, count,
                count * config.prosperityValue(rarity))));

        return new ProsperityFactors(factors, of(roster));
    }

    private int worth(@NotNull Settler settler) {
        return config.prosperityValue(settler.getRarity());
    }

    @UpdateEvent(delay = 600_000)
    public void save() {
        for (SiteInstance instance : new ArrayList<>(instances.all())) {
            final SiteKey key = instance.getKey();
            if (key.getSiteId().equals(Camps.SITE_ID) && Bukkit.getWorld(instance.getWorldName()) != null) {
                settlers.roster(key).ifPresent(roster -> store.save(key.getOwnerId(), of(roster)));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDisband(@NotNull ClanDisbandEvent event) {
        store.delete(event.getClan().getId());
    }

    @EventHandler
    public void onDisbandedElsewhere(@NotNull ClanDisbandedElsewhereEvent event) {
        store.delete(event.getClan().getId());
    }
}
