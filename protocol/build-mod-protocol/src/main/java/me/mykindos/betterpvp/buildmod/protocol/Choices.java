package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** The first of the values that {@link FindChoices} asked for. */
@Value
public class Choices {

    String datapointType;
    String property;
    String search;
    /** How many there are in all. */
    int found;
    List<String> values;
}
