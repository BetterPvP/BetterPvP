package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.resource.CampResources;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceOverflow;
import me.mykindos.betterpvp.clans.world.camp.storage.LockboxReturn;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.JobRule;
import me.mykindos.betterpvp.core.world.construction.ResourceLedger;
import me.mykindos.betterpvp.core.world.construction.StructureContents;
import me.mykindos.betterpvp.core.world.settler.crew.CrewRule;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Everything construction needs from a camp: its holding is kept on the camp record, it pays in Wood, Stone and Iron,
 * and each rank does what the clan allows.
 */
@Singleton
public class CampConstruction implements ConstructionSite {

    /** The structure a camp needs before it can build others or have settlers. */
    public static final String GREAT_HALL = "great_hall";

    private final CampStore store;
    private final CampResources resources;
    private final CampPermissions permissions;
    private final ResourceOverflow overflow;
    private final CrewRule crews;
    private final LockboxReturn lockboxReturn;

    @Inject
    CampConstruction(@NotNull CampStore store, @NotNull CampResources resources,
                     @NotNull CampPermissions permissions,
                     @NotNull ResourceOverflow overflow, @NotNull CrewRule crews,
                     @NotNull ConstructionSites sites, @NotNull LockboxReturn lockboxReturn) {
        this.store = store;
        this.resources = resources;
        this.permissions = permissions;
        this.overflow = overflow;
        this.crews = crews;
        this.lockboxReturn = lockboxReturn;
        sites.register(Camps.SITE_ID, this);
    }

    @Override
    public @NotNull Optional<Holding> holding(@NotNull SiteKey site) {
        return store.cached(site.getOwnerId()).map(Camp::getHolding);
    }

    @Override
    public void changed(@NotNull SiteKey site) {
        store.changed(site.getOwnerId());
    }

    @Override
    public @NotNull ResourceLedger ledger() {
        return resources;
    }

    @Override
    public boolean allows(@NotNull Player player, @NotNull SiteKey site, @NotNull ConstructionAction action) {
        return permissions.allows(player, site.getOwnerId(), action);
    }

    /** Every job is worked by a crew of Workers. */
    @Override
    public @NotNull List<JobRule> jobRules() {
        return List.of(crews);
    }

    @Override
    public @NotNull List<StructureContents> contents() {
        return List.of(overflow, lockboxReturn);
    }
}
