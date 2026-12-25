package me.mykindos.betterpvp.core.framework.statusbar;

import lombok.Value;
import net.kyori.adventure.text.format.TextColor;

/**
 * The colours the {@link StatusBar} draws health with: the {@code base} fill, the {@code bonus} on top of it, and the
 * {@code lost} part that shows for a moment after a hit. The base and bonus are those of the fill's light top row, and
 * the pack darkens the rest of the fill.
 * <p>
 * The bar is red unless an active {@link HealthBarTint} effect swaps in its own palette, such as green under Poison.
 */
@Value
public class HealthBarPalette {

    TextColor base;
    TextColor bonus;
    TextColor lost;
}
