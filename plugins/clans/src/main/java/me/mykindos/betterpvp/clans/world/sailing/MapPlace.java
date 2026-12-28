package me.mykindos.betterpvp.clans.world.sailing;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/** A place on the world map: one site, or a tier of resource islands the game picks one of. */
@Getter
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public enum MapPlace {

    CAMP(Camps.SITE_ID, 0),
    SPAWN("spawn", 0),
    VELORAN("aldenmark", 0),
    NEAR(null, 1),
    FAR(null, 2),
    OUTER(null, 3);

    /** The site it stands for, or null for a tier. */
    private final @Nullable String siteId;
    /** The tier of its islands, or 0 for a single site. */
    private final int tier;

    /** The id the map screens and their translation keys use. */
    public @NotNull String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public @NotNull Component displayName() {
        return Translations.component("clans.map." + id() + ".name");
    }

    /** Whether clouds cover it until the clan has a Watchtower. */
    public boolean isClouded() {
        return tier > 1;
    }

    public static @NotNull MapPlace byId(@NotNull String id) {
        return valueOf(id.toUpperCase(Locale.ROOT));
    }

    static @NotNull Optional<MapPlace> ofSite(@NotNull String siteId) {
        for (MapPlace place : values()) {
            if (siteId.equals(place.siteId)) {
                return Optional.of(place);
            }
        }
        return Optional.empty();
    }
}
