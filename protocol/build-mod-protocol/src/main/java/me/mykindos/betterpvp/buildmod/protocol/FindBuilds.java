package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks for the builds with {@code search} in their name or in that of someone who is in them, from {@code offset} on. Answered with a {@link BuildPage}. */
@Value
public class FindBuilds {

    String search;
    int offset;
}
