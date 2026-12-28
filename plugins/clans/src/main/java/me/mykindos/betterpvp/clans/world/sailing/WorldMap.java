package me.mykindos.betterpvp.clans.world.sailing;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiRegistry;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The map at a ship's helm. It has two looks, a painted map ({@code gui/map_painted.json}) and an old sea chart
 * ({@code gui/map_chart.json}), and opens the one the player used last. Both show the same places and lead to the same
 * voyages.
 */
@Singleton
public class WorldMap {

    private static final String PAINTED = "painted";
    private static final String CHART = "chart";
    private static final String NOWHERE = "";

    private final Clans clans;
    private final GuiScreens screens;
    private final ShipDestinations destinations;
    private final CampStore camps;
    private final ClientManager clientManager;
    private final CrewService crews;

    @Inject
    WorldMap(@NotNull Clans clans, @NotNull GuiScreens screens, @NotNull ShipDestinations destinations,
             @NotNull CampStore camps, @NotNull ClientManager clientManager, @NotNull CrewService crews) {
        this.clans = clans;
        this.screens = screens;
        this.destinations = destinations;
        this.camps = camps;
        this.clientManager = clientManager;
        this.crews = crews;
    }

    /** Registers what the map's screen files name, on every server, since every server checks the files. */
    public static void register(@NotNull GuiRegistry registry) {
        registry.elementType("clans", "map_name", new MapNameElement());
        registry.textStyle("clans", "map_ink", text -> ink(text, 0x4A2F1A));
        registry.textStyle("clans", "map_ink_muted", text -> ink(text, 0x8C6A42));
    }

    private static @NotNull Component ink(@NotNull Component text, int colour) {
        return text.color(TextColor.color(colour)).shadowColor(ShadowColor.none());
    }

    /** Opens the map. The clan's camp may be on another server, so its record is read again first. */
    public void open(@NotNull Player player) {
        final Optional<SiteKey> camp = destinations.campOf(player);
        if (camp.isEmpty()) {
            show(player, NOWHERE);
            return;
        }
        // A record that can't be read leaves the clouds as this server last knew them
        camps.load(camp.get().getOwnerId()).whenComplete((read, error) -> UtilServer.runTask(clans, () -> {
            // The ship may have left while the record was read
            if (player.isOnline() && crews.captainedBy(player.getUniqueId()).filter(crew -> !crew.isSailing()).isPresent()) {
                show(player, NOWHERE);
            }
        }));
    }

    private void show(@NotNull Player player, @NotNull String place) {
        screens.open(player, "clans:map_" + look(player), state(player, place), Map.of(
                "select", context -> select(context.getPlayer(), context),
                "switch", context -> switchLook(context.getPlayer(), context),
                "sail", context -> sail(context.getPlayer(), context)));
    }

    private @NotNull String look(@NotNull Player player) {
        return client(player).<String>getProperty(ClientProperty.NAVIGATION_MAP).orElse(PAINTED);
    }

    private @NotNull Client client(@NotNull Player player) {
        return clientManager.search().online(player);
    }

    private @NotNull ActionResult switchLook(@NotNull Player player, @NotNull ActionHandler.Context context) {
        client(player).saveProperty(ClientProperty.NAVIGATION_MAP, look(player).equals(PAINTED) ? CHART : PAINTED);
        show(player, shown(context));
        return ActionResult.none();
    }

    /** Opens a place's card, or closes it when it's the one already open. */
    private @NotNull ActionResult select(@NotNull Player player, @NotNull ActionHandler.Context context) {
        final String place = String.valueOf(context.arg("place"));
        return refresh(player, place.equals(shown(context)) ? NOWHERE : place);
    }

    private @NotNull ActionResult sail(@NotNull Player player, @NotNull ActionHandler.Context context) {
        final MapPlace place = MapPlace.valueOf(shown(context).toUpperCase(Locale.ROOT));
        final Optional<ShipDestination> course = isReachable(player, place)
                ? destinations.courseTo(player, place) : Optional.empty();
        if (course.isEmpty()) {
            // What can be reached changed since the card opened, so show why it can't now
            return refresh(player, place.id());
        }
        course.get().select(player);
        return ActionResult.close();
    }

    private static @NotNull String shown(@NotNull ActionHandler.Context context) {
        return String.valueOf(context.getState().get("place"));
    }

    private @NotNull ActionResult refresh(@NotNull Player player, @NotNull String place) {
        return ActionResult.update(state -> state(player, place).forEach(state::set));
    }

    private boolean isReachable(@NotNull Player player, @NotNull MapPlace place) {
        return !place.isClouded() || hasWatchtower(player);
    }

    private boolean hasWatchtower(@NotNull Player player) {
        return destinations.campOf(player)
                .flatMap(camp -> camps.cached(camp.getOwnerId()))
                .filter(camp -> camp.getHolding().hasBuilt(CampStructures.WATCHTOWER))
                .isPresent();
    }

    private @NotNull Map<String, Object> state(@NotNull Player player, @NotNull String shown) {
        final Locale locale = player.locale();
        final Optional<MapPlace> here = destinations.standingOn(player);
        final Map<String, Object> state = new HashMap<>();
        state.put("place", shown);
        state.put("here", here.map(MapPlace::id).orElse(NOWHERE));
        state.put("has_camp", destinations.campOf(player).isPresent());
        state.put("watchtower", hasWatchtower(player));
        state.put("lettered", Stream.of(MapPlace.values())
                .map(place -> PlainTextComponentSerializer.plainText().serialize(Translations.render(place.displayName(), locale)))
                .allMatch(MapNameElement::covers));
        for (MapPlace place : MapPlace.values()) {
            if (place.id().equals(shown)) {
                state.putAll(card(player, place, here.orElse(null)));
            }
        }
        return state;
    }

    private @NotNull Map<String, Object> card(@NotNull Player player, @NotNull MapPlace place, @Nullable MapPlace here) {
        final Optional<ShipDestination> course = destinations.courseTo(player, place);
        final boolean open = course.isPresent() && isReachable(player, place);
        final Component note;
        if (place == here) {
            note = Translations.component("clans.map.here");
        } else if (open) {
            note = crossing(course.get().timingFrom(destinations.siteOf(player).orElse(null)));
        } else if (place == MapPlace.CAMP && destinations.campOf(player).isEmpty()) {
            note = Translations.component("clans.map.camp.none");
        } else {
            note = Translations.component("clans.map.unreachable");
        }
        final Locale locale = player.locale();
        return Map.of(
                "tier", place.getTier(),
                "name", Translations.render(place.displayName(), locale),
                "about", Translations.render(Translations.component(place.getTier() > 0 ? "clans.map.isles.about"
                        : "clans.map." + place.id() + ".about"), locale),
                "note", Translations.render(note, locale),
                "open", open);
    }

    private static @NotNull Component crossing(@NotNull TransitTiming timing) {
        final Component shortest = Component.text(timing.getMinSeconds());
        return timing.getMinSeconds() == timing.getMaxSeconds()
                ? Translations.component("clans.map.crossing.exact", shortest)
                : Translations.component("clans.map.crossing.range", shortest, Component.text(timing.getMaxSeconds()));
    }
}
