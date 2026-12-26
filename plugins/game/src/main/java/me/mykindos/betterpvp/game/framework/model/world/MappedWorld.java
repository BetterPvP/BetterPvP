package me.mykindos.betterpvp.game.framework.model.world;

import lombok.Getter;
import lombok.Setter;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.datapoints.MapMetadata;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.Region;
import net.lingala.zip4j.ZipFile;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Represents a {@link BPvPWorld} with a {@link MapMetadata} and a list of {@link Region}s
 */
@Getter
@Setter
public class MappedWorld extends BPvPWorld {

    private final File zipFileTemplate;
    private final MapMetadata metadata;
    private final List<Region> regions;
    private final PerspectiveRegion spawnpoint;
    private BoundingBox bounds;

    @SneakyThrows
    public MappedWorld(@NotNull File zipFileTemplate, MapMetadata metadata, List<Region> regions, PerspectiveRegion spawnpoint) {
        super(getZipNameWithoutExtension(zipFileTemplate));
        this.zipFileTemplate = zipFileTemplate;
        this.metadata = metadata;
        this.regions = regions;
        this.spawnpoint = spawnpoint;
    }

    public static String getZipNameWithoutExtension(File zipFile) {
        String name = zipFile.getName();
        if (name.toLowerCase().endsWith(".zip")) {
            return name.substring(0, name.length() - 4);
        }
        return name;
    }

    @SneakyThrows
    @Override
    public void createWorld() {
        // A loaded world's files are in use, so it is never deleted and extracted again underneath itself
        if (isLoaded()) {
            return;
        }

        // Extract the world to its import folder, clearing any copy a previous game left in either place
        UtilWorld.deleteWorldFolders(getName());
        final File destination = UtilWorld.getImportFolder(getName());

        // Unzip the map
        try (ZipFile zip = new ZipFile(zipFileTemplate)) {
            zip.extractAll(destination.getAbsolutePath());
        } catch (IOException e) {
            throw new RuntimeException("Failed to extract world zip file", e);
        }

        // Load it
        super.createWorld();

        // Set the world properties
        final World world = Objects.requireNonNull(getWorld());
        for (Entity entity : world.getEntities()) {
            if (!(entity instanceof Player)) {
                entity.remove();
            }
        }
        regions.forEach(region -> region.setWorld(world));
        world.setWeatherDuration(0);
        world.setStorm(false);
        world.setThundering(false);
        world.setClearWeatherDuration(Integer.MAX_VALUE);
        world.setGameRule(GameRules.KEEP_INVENTORY, true);
        world.setGameRule(GameRules.LOCATOR_BAR, false);
        world.setGameRule(GameRules.MOB_GRIEFING, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        world.setGameRule(GameRules.MOB_DROPS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setGameRule(GameRules.SPECTATORS_GENERATE_CHUNKS, false);
        world.setGameRule(GameRules.RAIDS, false);
        world.setGameRule(GameRules.SPAWN_PATROLS, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setAutoSave(false);
        world.setDifficulty(Difficulty.HARD);

        var paperConfig = ((CraftWorld) world).getHandle().getLevel().paperConfig();
        paperConfig.chunks.preventMovingIntoUnloadedChunks = true;
    }

    @SneakyThrows
    @Override
    public void unloadWorld() {
        // Unload the world
        super.unloadWorld();

        // Delete the world
        UtilWorld.deleteWorldFolders(getName());
    }

    @Override
    public void createWorld(WorldCreator creator) {
        throw new UnsupportedOperationException();
    }

    public <T extends Region> Stream<T> findRegion(String name, Class<T> type) {
        return regions.stream()
                .filter(region -> region.getName().trim().equals(name))
                .filter(type::isInstance)
                .map(type::cast);
    }

    public <T extends Region> Stream<T> regexRegion(String regex, Class<T> type) {
        return regions.stream()
                .filter(region -> region.getName().trim().matches(regex))
                .filter(type::isInstance)
                .map(type::cast);
    }

    public Optional<BoundingBox> getBoundingBox() {
        return Optional.ofNullable(bounds);
    }

    public boolean isInsideBoundingBox(Location location) {
        if (bounds == null) {
            return location.getY() <= getMetadata().getMaxHeight();
        }

        return bounds.contains(location.getX(), location.getY(), location.getZ());
    }
}
