package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.Preconditions;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.List;
import java.util.UUID;

/** A route. Each point keeps its direction, so whoever stops there knows which way to face. */
@Getter
public class PathRegion implements Region {

    private final UUID id;
    private final RegionOptions options;
    @Setter
    private String name;
    private final List<Location> points;

    public PathRegion(String name, List<Location> points, RegionOptions options) {
        this(UUID.randomUUID(), name, points, options);
    }

    public PathRegion(String name, List<Location> points) {
        this(name, points, RegionOptions.builder().build());
    }

    @JsonCreator
    public PathRegion(@JsonProperty("id") UUID id, @JsonProperty("name") String name,
                      @JsonProperty("points") List<Location> points, @JsonProperty("options") RegionOptions options) {
        Preconditions.checkArgument(points != null && !points.isEmpty(), "A path needs at least one point");
        this.id = id;
        this.name = name;
        this.options = options;
        this.points = points.stream().map(Location::clone).toList();
    }

    public List<Location> getPoints() {
        return points.stream().map(Location::clone).toList();
    }

    public int size() {
        return points.size();
    }

    /** Whether a location is within half a block of one of the points. */
    @Override
    public boolean contains(Location location) {
        return location.getWorld() != null && location.getWorld().equals(getWorld())
                && points.stream().anyMatch(point -> point.distanceSquared(location) <= 0.25);
    }

    @Override
    public RegionType getType() {
        return RegionType.PATH;
    }

    @Override
    public World getWorld() {
        return points.getFirst().getWorld();
    }

    @Override
    public void setWorld(World world) {
        points.forEach(point -> point.setWorld(world));
    }
}
