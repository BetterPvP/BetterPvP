package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Value;

/** The buttons the mod shows in the escape menu until the player leaves the server. */
@Value
public class Buttons {

    List<Button> buttons;

    @Value
    @AllArgsConstructor
    public static class Button {

        /** What the mod sends back in {@link Press}. */
        String action;

        /** The item drawn on it, such as {@code minecraft:brush}. */
        String icon;

        /** Shown above it while the mouse is on it, in the player's language. */
        String label;

        /** A web page to open instead of telling the server. Null for the other buttons. */
        String link;

        public Button(String action, String icon, String label) {
            this(action, icon, label, null);
        }
    }
}
