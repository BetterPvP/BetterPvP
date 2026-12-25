package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** The buttons the mod shows in the escape menu until the player leaves the server. */
@Value
public class Buttons {

    List<Button> buttons;

    @Value
    public static class Button {

        /** What the mod sends back in {@link Press}. */
        String action;

        /** The item drawn on it, such as {@code minecraft:brush}. */
        String icon;

        /** Shown above it while the mouse is on it, in the player's language. */
        String label;
    }
}
