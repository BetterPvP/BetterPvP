package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks for the picture of a build. Answered with a {@link BuildPicture} when there is one. */
@Value
public class FindPicture {

    String build;
}
