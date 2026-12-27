package me.mykindos.betterpvp.core.world.construction;

import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Everything construction needs from the module that owns a kind of site: where its holdings are kept, what pays for
 * building, who may do what, and any rules of its own. Registered per site id with {@link ConstructionSites}, so
 * core never learns what the owner of a site is.
 */
public interface ConstructionSite {

    /** The holding for {@code site}, or empty if its record is not loaded. */
    @NotNull Optional<Holding> holding(@NotNull SiteKey site);

    /** Called after every change to a holding, so its record can be written down. */
    void changed(@NotNull SiteKey site);

    @NotNull ResourceLedger ledger();

    /** Whether {@code player} may take {@code action} on {@code site}. */
    boolean allows(@NotNull Player player, @NotNull SiteKey site, @NotNull ConstructionAction action);

    /** The share of what {@code structure} cost to build that demolishing it gives back. */
    default double demolishRefund(@NotNull SiteKey site, @NotNull PlacedStructure structure,
                                  @NotNull StructureType type) {
        return type.getFlags().getDemolishRefund();
    }

    default @NotNull List<JobRule> jobRules() {
        return List.of();
    }

    default @NotNull List<StructureContents> contents() {
        return List.of();
    }
}
