package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import org.bukkit.Location;

import java.util.UUID;

@Getter
public class PerspectiveRegion extends PointRegion {

    private final float yaw;
    private final float pitch;

    public PerspectiveRegion(String name, Location location, RegionOptions options) {
        this(UUID.randomUUID(), name, location, options, location.getYaw(), location.getPitch());
    }

    public PerspectiveRegion(String name, Location location) {
        this(name, location, RegionOptions.builder().build());
    }

    @JsonCreator
    public PerspectiveRegion(@JsonProperty("id") UUID id, @JsonProperty("name") String name,
                             @JsonProperty("location") Location location, @JsonProperty("options") RegionOptions options,
                             @JsonProperty("yaw") float yaw, @JsonProperty("pitch") float pitch) {
        super(id, name, facing(location, yaw, pitch), options);
        this.yaw = yaw;
        this.pitch = pitch;
    }

    private static Location facing(Location location, float yaw, float pitch) {
        final Location facing = location.clone();
        facing.setYaw(yaw);
        facing.setPitch(pitch);
        return facing;
    }

    @Override
    public boolean contains(Location other) {
        return super.contains(other) && yaw == other.getYaw() && pitch == other.getPitch();
    }

    @Override
    public RegionType getType() {
        return RegionType.PERSPECTIVE;
    }
}
