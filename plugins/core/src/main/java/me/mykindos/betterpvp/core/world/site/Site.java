package me.mykindos.betterpvp.core.world.site;

import lombok.Value;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * Somewhere a player can be, such as a landmark, a hub, an expedition or a clan's camp.
 * <p>
 * A site says what a place is and how it behaves, never what is in it. Zones, props, NPCs and resource nodes reach a
 * world through the world content pipeline.
 */
@Value
public class Site {

    @NotNull String id;
    @NotNull Component displayName;
    @NotNull WorldSource worldSource;
    @NotNull SitePolicy policy;

    /** How long the crossing to it takes, from anywhere {@link #routes} doesn't name. */
    @NotNull TransitTiming timing;

    /** How long the crossing takes from particular sites, by the id of the site departed from. */
    @NotNull Map<String, TransitTiming> routes;

    /** The tiers of resource islands it belongs to, or empty for a site that is not one of them. */
    @NotNull Set<Integer> tiers;

    /** The marker naming this site's landing spots. */
    @NotNull String arrivalMarker;

    /** Which of those spots a party is put down at. */
    @NotNull ArrivalDistribution arrival;

    public @NotNull SiteKey key() {
        return SiteKey.of(id);
    }

    /**
     * How long the crossing from {@code originId} takes.
     *
     * @param originId the site departed from, or null when the departure was not from a site
     */
    public @NotNull TransitTiming timingFrom(@Nullable String originId) {
        return originId == null ? timing : routes.getOrDefault(originId, timing);
    }

    /** The key for one owner's instances of this site. */
    public @NotNull SiteKey keyFor(long ownerId) {
        return SiteKey.of(id, ownerId);
    }
}
