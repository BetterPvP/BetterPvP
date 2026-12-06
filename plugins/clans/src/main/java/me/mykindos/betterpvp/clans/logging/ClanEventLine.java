package me.mykindos.betterpvp.clans.logging;

import me.mykindos.betterpvp.clans.clans.repository.ClanEventRecord;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * A clan event as one line of the clan log. Every key takes the same arguments, so each language words the line its
 * own way: {0} the player who acted, {1} the player it was done to, {2} the clan, {3} the other clan, and {4} the rank,
 * chunk or place it names.
 */
public final class ClanEventLine {

    private static final Component UNKNOWN = Component.text("?");

    private ClanEventLine() {
    }

    /** The key of an event recorded as {@code type}, such as {@code clans.log.alliance-request}. */
    public static @NotNull String key(@NotNull String type) {
        return "clans.log." + type.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static @NotNull Component line(@NotNull ClanEventRecord event) {
        // A log copied from before clan events keeps the English line it was written with
        if (event.getMessage() != null) {
            return Component.text(event.getMessage(), NamedTextColor.GRAY);
        }
        return Translations.component(keyOf(event), name(event.getActorName(), NamedTextColor.YELLOW),
                        name(event.getTargetName(), NamedTextColor.YELLOW), name(event.getClanName(), NamedTextColor.AQUA),
                        name(event.getTargetClanName(), NamedTextColor.AQUA), detail(event))
                .color(NamedTextColor.GRAY);
    }

    private static @NotNull String keyOf(@NotNull ClanEventRecord event) {
        return switch (event.getType()) {
            case "SETCORE" -> event.getLocation() == null ? "clans.log.core-removed" : key(event.getType());
            // A clan that ran out of energy was disbanded by no one
            case "DISBAND" -> event.getActorName() == null ? "clans.log.disbanded" : key(event.getType());
            default -> key(event.getType());
        };
    }

    private static @NotNull Component name(@Nullable String name, @NotNull NamedTextColor color) {
        return (name == null ? UNKNOWN : Component.text(name)).color(color);
    }

    private static @NotNull Component detail(@NotNull ClanEventRecord event) {
        if (event.getRank() != null) {
            return Translations.component("clans.camp.rank." + event.getRank().toLowerCase(Locale.ROOT))
                    .color(NamedTextColor.GREEN);
        }
        final String place = event.getChunk() != null ? event.getChunk() : event.getLocation();
        return place == null ? Component.empty() : Component.text(place, NamedTextColor.WHITE);
    }
}
