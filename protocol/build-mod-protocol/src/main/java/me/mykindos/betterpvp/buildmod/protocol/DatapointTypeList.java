package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;
import me.mykindos.betterpvp.datapoint.DatapointType;

/** Every type of datapoint that the game reads, in answer to {@link Hello}. */
@Value
public class DatapointTypeList {

    List<DatapointType> types;
}
