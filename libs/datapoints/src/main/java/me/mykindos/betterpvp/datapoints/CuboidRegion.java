package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.Preconditions;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Objects;
import java.util.UUID;

/** A box between two corners. The blocks of both corners are inside. */
@Getter
public class CuboidRegion implements Region {

    private final UUID id;
    @Setter
    private String name;
    private final Location min;
    private final Location max;
    private final RegionOptions options;

    /** Takes any two opposite corners. */
    public CuboidRegion(String name, Location first, Location second, RegionOptions options) {
        this(UUID.randomUUID(), name, corner(first, second, true), corner(first, second, false), options);
    }

    public CuboidRegion(String name, Location first, Location second) {
        this(name, first, second, RegionOptions.builder().build());
    }

    /** Keeps the corners as they are, so {@code min} has to be the lowest one. */
    @JsonCreator
    public CuboidRegion(@JsonProperty("id") UUID id, @JsonProperty("name") String name, @JsonProperty("min") Location min,
                        @JsonProperty("max") Location max, @JsonProperty("options") RegionOptions options) {
        this.id = id;
        this.name = name;
        this.min = min.clone();
        this.max = max.clone();
        this.options = options;
    }

    private static Location corner(Location first, Location second, boolean lowest) {
        Preconditions.checkArgument(Objects.equals(first.getWorld(), second.getWorld()), "Both corners have to be in one world");
        return new Location(first.getWorld(), pick(first.getX(), second.getX(), lowest), pick(first.getY(), second.getY(), lowest),
                pick(first.getZ(), second.getZ(), lowest));
    }

    private static double pick(double first, double second, boolean lowest) {
        return lowest ? Math.min(first, second) : Math.max(first, second);
    }

    @Override
    public boolean contains(Location location) {
        return location.getWorld() != null && location.getWorld().equals(getWorld())
                && location.getBlockX() >= min.getBlockX() && location.getBlockX() <= max.getBlockX()
                && location.getBlockY() >= min.getBlockY() && location.getBlockY() <= max.getBlockY()
                && location.getBlockZ() >= min.getBlockZ() && location.getBlockZ() <= max.getBlockZ();
    }

    public Location getMin() {
        return min.clone();
    }

    public Location getMax() {
        return max.clone();
    }

    @Override
    public RegionType getType() {
        return RegionType.CUBOID;
    }

    @Override
    public World getWorld() {
        return min.getWorld();
    }

    @Override
    public void setWorld(World world) {
        min.setWorld(world);
        max.setWorld(world);
    }
}
