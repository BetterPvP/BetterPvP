package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.Preconditions;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Several boxes that count as one datapoint. They all have its options. */
@Getter
public class PolygonRegion implements Region {

    private final UUID id;
    private final RegionOptions options;
    @Setter
    private String name;
    private final List<CuboidRegion> children;

    public PolygonRegion(String name, List<CuboidRegion> children, RegionOptions options) {
        this(UUID.randomUUID(), name, children, options);
    }

    public PolygonRegion(String name, List<CuboidRegion> children) {
        this(name, children, RegionOptions.builder().build());
    }

    @JsonCreator
    public PolygonRegion(@JsonProperty("id") UUID id, @JsonProperty("name") String name,
                         @JsonProperty("children") List<CuboidRegion> children, @JsonProperty("options") RegionOptions options) {
        Preconditions.checkArgument(children != null && !children.isEmpty(), "A polygon needs at least one box");
        final World world = children.getFirst().getWorld();
        Preconditions.checkArgument(children.stream().allMatch(child -> Objects.equals(world, child.getWorld())),
                "All boxes have to be in one world");
        this.id = id;
        this.name = name;
        this.options = options;
        this.children = children.stream()
                .map(child -> new CuboidRegion(child.getId(), child.getName(), child.getMin(), child.getMax(), options)).toList();
    }

    @Override
    public boolean contains(Location location) {
        return children.stream().anyMatch(child -> child.contains(location));
    }

    @Override
    public RegionType getType() {
        return RegionType.POLYGON;
    }

    @Override
    public World getWorld() {
        return children.getFirst().getWorld();
    }

    @Override
    public void setWorld(World world) {
        children.forEach(child -> child.setWorld(world));
    }
}
