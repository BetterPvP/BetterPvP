package me.mykindos.betterpvp.clans.world.sailing;

import lombok.Getter;
import me.mykindos.betterpvp.core.world.site.Party;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * One {@link Site} offered at a ship's helm as somewhere to travel to.
 * <p>
 * One class covers every kind of site, because which kind it is belongs to the site's own policy and nothing here has
 * to ask. Sailing to it does not teleport the captain. It starts a {@link Voyage} for their whole {@link Crew}, and the
 * instance is only located once that voyage ends, which for an instanced site is what avoids holding an empty world
 * open for the length of the journey. Only the server it runs on is started as they leave.
 */
@Getter
public class ShipDestination implements Landfall {

    private final SiteKey siteKey;
    private final Site site;
    private final Component displayName;

    private final VoyageService voyageService;
    private final Placement placement;

    public ShipDestination(@NotNull Site site, @NotNull SiteKey siteKey, @NotNull Component displayName,
                           @NotNull VoyageService voyageService, @NotNull Placement placement) {
        this.site = site;
        this.siteKey = siteKey;
        this.displayName = displayName;
        this.voyageService = voyageService;
        this.placement = placement;
    }

    @Override
    public @NotNull Component displayName() {
        return displayName;
    }

    @Override
    public @NotNull TransitTiming timingFrom(@Nullable String originId) {
        return site.timingFrom(originId);
    }

    /**
     * Whether a course can be set at all. Whether the place itself is ready is not asked here: a site that has to be
     * made is made when the crew arrives.
     */
    public boolean isReady() {
        return placement.isLocal(site);
    }

    /** Starts the voyage for a whole crew. */
    public void sail(@NotNull Crew crew) {
        voyageService.begin(crew, this);
    }

    @Override
    public void prepare() {
        placement.prepare(siteKey);
    }

    /**
     * Finds the crew one instance and puts them all in it. The whole crew is asked for at once, which is what makes a
     * group that sailed together land together rather than on a copy each.
     */
    @Override
    public @NotNull CompletableFuture<List<Player>> setAshore(@NotNull List<Player> sailors) {
        if (sailors.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }

        return placement.locate(siteKey, partyOf(sailors)).thenCompose(handle -> placement.sendEach(sailors, handle));
    }

    /**
     * The crew's own party less anybody who left on the way, since only those still at sea are being put ashore.
     * Order is kept so the party lands in the order it sailed, captain first.
     */
    private @NotNull Party partyOf(@NotNull List<Player> sailors) {
        final Set<UUID> members = new LinkedHashSet<>();
        sailors.forEach(sailor -> members.add(sailor.getUniqueId()));
        return Party.of(sailors.getFirst().getUniqueId(), members);
    }
}
