package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

@Getter
public class PointRegion implements Region {

    private final UUID id;
    @Setter
    private String name;
    private final Location location;
    private final RegionOptions options;

    public PointRegion(String name, Location location, RegionOptions options) {
        this(UUID.randomUUID(), name, location, options);
    }

    public PointRegion(String name, Location location) {
        this(name, location, RegionOptions.builder().build());
    }

    @JsonCreator
    public PointRegion(@JsonProperty("id") UUID id, @JsonProperty("name") String name,
                       @JsonProperty("location") Location location, @JsonProperty("options") RegionOptions options) {
        this.id = id;
        this.name = name;
        this.location = location.clone();
        this.options = options;
    }

    public Location getLocation() {
        return location.clone();
    }

    @Override
    public boolean contains(Location other) {
        return location.x() == other.x() && location.y() == other.y() && location.z() == other.z();
    }

    @Override
    public RegionType getType() {
        return RegionType.POINT;
    }

    @Override
    public World getWorld() {
        return location.getWorld();
    }

    @Override
    public void setWorld(World world) {
        location.setWorld(world);
    }
}
