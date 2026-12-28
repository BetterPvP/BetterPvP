package me.mykindos.betterpvp.clans.world.ship.crew;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Captains' faces as text, from their own skins, so the resource pack holds no picture of them. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CaptainHeads {

    /** The most heads a waypoint shows. */
    static final int ROW = 10;

    /** The low three bits of red and blue, and of green, by which {@code text.vsh} knows a waypoint. */
    private static final int SIGNATURE = 5;
    private static final int SIGNATURE_GREEN = 7;
    private static final int CLAN_RING = 1;
    private static final int ALLY_RING = 2;

    /** A captain's face, 8 pixels wide and high. */
    public static @NotNull Component face(@NotNull Player captain, @NotNull Player viewer) {
        // The client keeps a head's texture by its profile, even after a resource pack reload has freed it, so each
        // login gets a profile of its own. Without the name, the client would look the profile up at Mojang.
        final String profile = captain.getUniqueId() + "/" + viewer.getLastLogin();
        final PlayerHeadObjectContents.Builder head = ObjectContents.playerHead()
                .name("captain")
                .id(UUID.nameUUIDFromBytes(profile.getBytes(StandardCharsets.UTF_8)));
        captain.getPlayerProfile().getProperties().forEach(property -> head.profileProperty(
                PlayerHeadObjectContents.property(property.getName(), property.getValue(), property.getSignature())));
        return Component.object(head.build()).shadowColor(ShadowColor.none());
    }

    /**
     * The faces of the captains in a row that leads the viewer to where it stands. The pack's text shader lays it out,
     * draws the ring around each head and keeps the row at the edge of the screen while its spot is out of view.
     */
    public static @NotNull Component waypoint(@NotNull List<WaitingCrew> crews, @NotNull Player viewer) {
        final int shown = Math.min(crews.size(), ROW);
        final TextComponent.Builder row = Component.text();
        for (int index = 0; index < shown; index++) {
            final WaitingCrew crew = crews.get(index);
            row.append(face(crew.getCaptain(), viewer).color(TextColor.color(index << 3 | SIGNATURE,
                    shown << 3 | SIGNATURE_GREEN,
                    (crew.isClanmate() ? CLAN_RING : ALLY_RING) << 3 | SIGNATURE)));
        }
        return row.build();
    }
}
