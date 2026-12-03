package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.map.claim.ClanClaimIndex;
import me.mykindos.betterpvp.clans.clans.map.cursor.MapCursorService;
import me.mykindos.betterpvp.clans.clans.map.data.MapSettings;
import me.mykindos.betterpvp.clans.clans.map.frame.MapFrameService;
import me.mykindos.betterpvp.clans.clans.map.renderer.BPvPMapRenderer;
import me.mykindos.betterpvp.clans.clans.map.terrain.MapTerrainService;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entry point and per-viewer state for the map.
 * <p>
 * Map system by <a href="https://github.com/areeoh/">Areeoh</a>, modified by Mykindos for 1.19+. Drawing belongs to
 * the terrain, frame and cursor services, so this class owns each viewer's settings and the wiring that starts them.
 */
@CustomLog
@Singleton
public class MapHandler {

    private final Clans clans;
    private final TypedConfig<MapConfig> config;
    // Providers, so the services that depend on this handler can be built after it
    private final Provider<BPvPMapRenderer> rendererProvider;
    private final Provider<MapCursorService> cursorService;
    private final Provider<MapFrameService> frameService;
    private final Provider<ClanClaimIndex> claimIndex;
    private final Provider<MapTerrainService> terrainService;

    @Getter
    private final Map<UUID, MapSettings> mapSettingsMap = new ConcurrentHashMap<>();

    @Inject
    MapHandler(Clans clans, TypedConfig<MapConfig> config, Provider<BPvPMapRenderer> rendererProvider,
               Provider<MapCursorService> cursorService, Provider<MapFrameService> frameService,
               Provider<ClanClaimIndex> claimIndex, Provider<MapTerrainService> terrainService) {
        this.clans = clans;
        this.config = config;
        this.rendererProvider = rendererProvider;
        this.cursorService = cursorService;
        this.frameService = frameService;
        this.claimIndex = claimIndex;
        this.terrainService = terrainService;
        // A tick's delay so every world is loaded before the shared map view is bound and terrain begins loading.
        UtilServer.runTaskLater(clans, this::loadMap, 1L);
    }

    public boolean isEnabled() {
        return config.get().isEnabled();
    }

    public int getUpdateInterval() {
        return config.get().getUpdateInterval();
    }

    public @NotNull MapSettings getOrCreateMapSettings(@NotNull Player player) {
        return mapSettingsMap.computeIfAbsent(player.getUniqueId(),
                ignored -> new MapSettings(player.getLocation().getBlockX(), player.getLocation().getBlockZ()));
    }

    /**
     * Binds the shared map view to the single renderer and starts the terrain, frame and cursor services.
     */
    public synchronized void loadMap() {
        try {
            final World world = Bukkit.getWorld(BPvPWorld.MAIN_WORLD_NAME);
            if (world == null) {
                log.error("Could not load map as main world does not exist").submit();
                return;
            }

            final MapView map = getOrCreateMapView(world);
            if (map.getRenderers().isEmpty() || !(map.getRenderers().getFirst() instanceof BPvPMapRenderer)) {
                for (MapRenderer renderer : map.getRenderers()) {
                    map.removeRenderer(renderer);
                }
                map.addRenderer(rendererProvider.get());
            }

            cursorService.get();
            frameService.get();
            claimIndex.get().rebuild();
            terrainService.get().prepare(world);
        } catch (Exception exception) {
            log.error("Failed to load map", exception).submit();
        }
    }

    private MapView getOrCreateMapView(World world) {
        final MapView map = Bukkit.getMap(0);
        return map == null ? Bukkit.createMap(world) : map;
    }

    /**
     * Schedules a save of every mapped world's terrain.
     */
    public void saveMapData() {
        terrainService.get().saveAll();
    }

    /**
     * Writes terrain on the calling thread and stops the map's worker threads. For shutdown, where scheduled tasks no
     * longer run reliably.
     */
    public void saveMapDataNow() {
        frameService.get().shutdown();
        terrainService.get().shutdown();
    }

    /**
     * Discards a world's terrain, on disk and in memory, and forces every viewer to redraw.
     */
    public void resetMapData(@NotNull World world) {
        terrainService.get().reset(world);
        forceRedrawAll();
    }

    public void forceRedrawAll() {
        mapSettingsMap.values().forEach(settings -> settings.setForceRedraw(true));
    }
}
