package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** The mod's first message on every server it joins. Our proxies and the build server answer with {@link Buttons}. */
@Value
public class Hello {

    /** The protocol of the mod this is compiled into. Goes up when an older mod or server can't follow a change. */
    public static final int PROTOCOL = 1;

    int protocol;
}
