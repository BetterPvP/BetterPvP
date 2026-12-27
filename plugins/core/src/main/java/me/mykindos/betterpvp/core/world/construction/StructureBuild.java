package me.mykindos.betterpvp.core.world.construction;

import lombok.AllArgsConstructor;
import lombok.Value;

import java.time.Duration;

/** What a structure looks like, and what building it takes. */
@Value
@AllArgsConstructor
public class StructureBuild {

    /** The name the schematic service loads the build under. */
    String schematic;
    ResourceCost cost;
    Duration time;
    /** How many Workers a job on the structure needs to start. 0 needs no crew. */
    int workers;

    public StructureBuild(String schematic, ResourceCost cost, Duration time) {
        this(schematic, cost, time, 0);
    }
}
