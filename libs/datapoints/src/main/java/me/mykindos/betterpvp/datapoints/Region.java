package me.mykindos.betterpvp.datapoints;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

/** A datapoint: a named place in a world that code looks up. The names of the shapes are part of the file format. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "@ctype")
@JsonSubTypes({
        @JsonSubTypes.Type(value = PointRegion.class, name = "PointRegion"),
        @JsonSubTypes.Type(value = PerspectiveRegion.class, name = "PerspectiveRegion"),
        @JsonSubTypes.Type(value = CuboidRegion.class, name = "CuboidRegion"),
        @JsonSubTypes.Type(value = PolygonRegion.class, name = "PolygonRegion"),
        @JsonSubTypes.Type(value = PathRegion.class, name = "PathRegion"),
})
public interface Region {

    UUID getId();

    String getName();

    void setName(String name);

    RegionOptions getOptions();

    boolean contains(Location location);

    @JsonIgnore
    RegionType getType();

    /** Null for a datapoint from a file, until {@link #setWorld(World)}. */
    @JsonIgnore
    World getWorld();

    void setWorld(World world);

    /** Structure files hold these names. */
    enum RegionType {
        POINT,
        /** A point with a direction. */
        PERSPECTIVE,
        CUBOID,
        /** Several cuboids that count as one. */
        POLYGON,
        /** Points in the order they are visited. */
        PATH
    }
}
