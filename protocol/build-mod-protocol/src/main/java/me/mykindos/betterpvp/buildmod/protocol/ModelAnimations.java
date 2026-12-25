package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** The animations that {@link FindAnimations} asked for. */
@Value
public class ModelAnimations {

    String model;
    List<String> animations;
}
