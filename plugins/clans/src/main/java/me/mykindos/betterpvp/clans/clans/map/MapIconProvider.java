package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.map.PointOfInterest;
import me.mykindos.betterpvp.core.map.events.MapPointOfInterestEvent;
import me.mykindos.betterpvp.core.utilities.WorldDatapoints;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.world.datapoint.RegionTags;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.map.MapCursor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Contributes map icons from datapoints. Any {@link PointRegion} tagged {@code icon:<type>} becomes a map icon at that
 * exact block, with an optional {@code caption:<text>}, in any world.
 * <p>
 * Results are cached per world until the plugin reloads, so the per-tick point-of-interest sweep just reads the cache.
 */
@CustomLog
@Singleton
public class MapIconProvider implements Listener, Reloadable {

    static final String ICON_TAG = "icon";
    static final String CAPTION_TAG = "caption";
    private static final MapCursor.Type DEFAULT_TYPE = MapCursor.Type.RED_MARKER;

    private final Map<String, List<PointOfInterest>> iconsByWorld = new ConcurrentHashMap<>();

    @Inject
    MapIconProvider() {
    }

    @EventHandler
    public void onPointsOfInterest(MapPointOfInterestEvent event) {
        for (World world : Bukkit.getWorlds()) {
            event.getPointsOfInterest().addAll(iconsByWorld.computeIfAbsent(world.getName(), ignored -> build(world)));
        }
    }

    @Override
    public void reload() {
        iconsByWorld.clear();
    }

    private List<PointOfInterest> build(World world) {
        final List<PointOfInterest> icons = new ArrayList<>();
        WorldDatapoints.readRegions(world).ifPresent(regions -> {
            for (Region region : regions) {
                if (!(region instanceof PointRegion point)) {
                    continue;
                }
                final RegionTags tags = RegionTags.of(region);
                if (!tags.has(ICON_TAG)) {
                    continue;
                }
                region.setWorld(world);
                final String caption = tags.getString(CAPTION_TAG, "").trim();
                icons.add(new PointOfInterest(point.getLocation(), caption.isEmpty() ? null : caption,
                        parseType(tags.getString(ICON_TAG, ""))));
            }
        });
        return icons;
    }

    private MapCursor.Type parseType(String raw) {
        try {
            final MapCursor.Type type = Registry.MAP_DECORATION_TYPE.get(NamespacedKey.minecraft(raw.trim().toLowerCase(Locale.ROOT)));
            return type != null ? type : DEFAULT_TYPE;
        } catch (IllegalArgumentException exception) {
            return DEFAULT_TYPE;
        }
    }
}
