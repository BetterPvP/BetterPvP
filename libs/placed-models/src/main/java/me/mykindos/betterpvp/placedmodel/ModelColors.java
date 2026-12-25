package me.mykindos.betterpvp.placedmodel;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.Value;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.jetbrains.annotations.Nullable;

/**
 * What a model is coloured, written as a list of {@code <colour>} and {@code <bone>=<colour>} with commas between them. A
 * colour by itself is for every bone that isn't named, so {@code 66aa88,flame=ffdd66} is a green lantern with a warm flame.
 * A colour is hex or one of Minecraft's sixteen names.
 */
@Value
public class ModelColors {

    /** Null leaves the bones without a colour of their own alone. */
    @Nullable Color overall;
    /** By the bone's name in lower case. */
    Map<String, Color> byBone;

    /** Empty when nothing is written there, or when one of them isn't a colour. */
    public static Optional<ModelColors> parse(String text) {
        Color overall = null;
        final Map<String, Color> byBone = new LinkedHashMap<>();
        for (String entry : text.split(",")) {
            final String trimmed = entry.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            final int equals = trimmed.indexOf('=');
            final Color color = parseColor(trimmed.substring(equals + 1).trim());
            if (color == null) {
                return Optional.empty();
            }
            if (equals < 0) {
                overall = color;
            } else {
                byBone.put(trimmed.substring(0, equals).trim().toLowerCase(Locale.ROOT), color);
            }
        }
        return overall == null && byBone.isEmpty() ? Optional.empty() : Optional.of(new ModelColors(overall, byBone));
    }

    private static @Nullable Color parseColor(String value) {
        final NamedTextColor named = NamedTextColor.NAMES.value(value.toLowerCase(Locale.ROOT));
        if (named != null) {
            return Color.fromRGB(named.value());
        }
        final String hex = value.startsWith("#") ? value.substring(1) : value;
        return hex.matches("[0-9A-Fa-f]{6}") ? Color.fromRGB(Integer.parseInt(hex, 16)) : null;
    }
}
