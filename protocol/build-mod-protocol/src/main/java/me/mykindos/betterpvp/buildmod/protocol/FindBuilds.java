package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks for the builds whose name has {@code search} in it, from {@code offset} on. Answered with a {@link BuildPage}. */
@Value
public class FindBuilds {

    String search;
    int offset;
}
