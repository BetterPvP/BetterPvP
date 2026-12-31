package me.mykindos.betterpvp.clans.world.sailing;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.ship.crew.Boarding;
import me.mykindos.betterpvp.clans.world.ship.crew.CaptainHeads;
import me.mykindos.betterpvp.clans.world.ship.crew.WaitingCrew;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiRegistry;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenState;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The map a navigator opens. It has two looks, a painted map ({@code gui/map_painted.json}) and an old sea chart
 * ({@code gui/map_chart.json}), and opens the one the player used last. A click on a place puts the player on the
 * navigator's ship as captain, and a click on a captain's head puts them in that crew.
 */
@Singleton
@CustomLog
public class WorldMap {

    private static final String PAINTED = "painted";
    private static final String CHART = "chart";
    private static final String NOWHERE = "";
    /** The most heads the box of a place with several crews holds. */
    static final int FAN = 21;
    private static final int FAN_COLUMNS = 7;

    private static final TextColor CLAN = TextColor.color(0x55A8FF);
    private static final TextColor ALLY = TextColor.color(0x5FE07A);
    private static final TextColor DIMMED = TextColor.color(0x8B8B8B);

    private final Clans clans;
    private final GuiScreens screens;
    private final ShipDestinations destinations;
    private final CampStore camps;
    private final ClientManager clientManager;
    private final Boarding boarding;

    @Inject
    WorldMap(@NotNull Clans clans, @NotNull GuiScreens screens, @NotNull ShipDestinations destinations,
             @NotNull CampStore camps, @NotNull ClientManager clientManager, @NotNull Boarding boarding) {
        this.clans = clans;
        this.screens = screens;
        this.destinations = destinations;
        this.camps = camps;
        this.clientManager = clientManager;
        this.boarding = boarding;
    }

    /** Registers what the map's screen files name, on every server, since every server checks the files. */
    public static void register(@NotNull GuiRegistry registry) {
        registry.elementType("clans", "map_name", new MapNameElement());
        registry.elementType("clans", "map_head", new MapHeadElement());
        registry.textStyle("clans", "map_ink", text -> ink(text, 0x4A2F1A));
        registry.textStyle("clans", "map_ink_muted", text -> ink(text, 0x8C6A42));
    }

    private static @NotNull Component ink(@NotNull Component text, int colour) {
        return text.color(TextColor.color(colour)).shadowColor(ShadowColor.none());
    }

    /** Opens the map at once, for the ship at a berth. */
    public void open(@NotNull Player player, @NotNull String berthId) {
        open(player, new Access(berthId, false));
    }

    /**
     * Opens the map for staff, with no clouds. A place the ship at {@code berthId} can't sail to, or any place when
     * there is no ship, takes them straight there.
     */
    public void openForStaff(@NotNull Player player, @Nullable String berthId) {
        open(player, new Access(berthId, true));
    }

    private void open(@NotNull Player player, @NotNull Access access) {
        show(player, access, NOWHERE);
        final ScreenState opened = screens.state(player);
        // The clan's camp may be on another server, so its record is read again. Clouds that turn out to be gone, or
        // back, are drawn when it's here. A record that can't be read leaves them as this server last knew them.
        final boolean cleared = destinations.hasWatchtower(player);
        destinations.campOf(player).ifPresent(camp -> camps.load(camp.getOwnerId()).thenRun(() -> UtilServer.runTask(clans, () -> {
            if (screens.state(player) == opened && destinations.hasWatchtower(player) != cleared) {
                show(player, access, NOWHERE);
            }
        })));
    }

    private void show(@NotNull Player player, @NotNull Access access, @NotNull String fan) {
        screens.open(player, "clans:map_" + look(player), state(player, access, fan), Map.of(
                "sail", context -> sail(context.getPlayer(), access, context),
                "crew", context -> crew(context.getPlayer(), access, context),
                "switch", context -> switchLook(context.getPlayer(), access, context)));
    }

    private @NotNull String look(@NotNull Player player) {
        return client(player).<String>getProperty(ClientProperty.NAVIGATION_MAP).orElse(PAINTED);
    }

    private @NotNull Client client(@NotNull Player player) {
        return clientManager.search().online(player);
    }

    private @NotNull ActionResult switchLook(@NotNull Player player, @NotNull Access access, @NotNull ActionHandler.Context context) {
        client(player).saveProperty(ClientProperty.NAVIGATION_MAP, look(player).equals(PAINTED) ? CHART : PAINTED);
        show(player, access, fan(context));
        return ActionResult.none();
    }

    private @NotNull ActionResult sail(@NotNull Player player, @NotNull Access access, @NotNull ActionHandler.Context context) {
        final MapPlace place = MapPlace.byId(String.valueOf(context.arg("place")));
        if (access.getBerthId() != null && destinations.courseTo(player, place).isPresent()) {
            boarding.takeShip(player, access.getBerthId(), place);
            return ActionResult.close();
        }
        final Optional<ShipDestination> direct = directTo(player, access, place);
        if (direct.isEmpty()) {
            // The place's tooltip says why it can't be reached, and that may have changed since the map was drawn
            return refresh(player, access, fan(context));
        }
        travel(player, direct.get());
        return ActionResult.close();
    }

    /** Where staff go without a ship. */
    private @NotNull Optional<ShipDestination> directTo(@NotNull Player player, @NotNull Access access, @NotNull MapPlace place) {
        return access.isStaff() ? destinations.staffCourseTo(player, place) : Optional.empty();
    }

    private void travel(@NotNull Player player, @NotNull ShipDestination destination) {
        // The destination's server may have to start first
        UtilMessage.message(player, "clans.prefix.travel", "clans.map.direct.leaving", destination.displayName());
        destination.setAshore(List.of(player)).whenComplete((left, error) -> {
            if (error != null) {
                log.error("Could not take {} to {}", player.getName(), destination.getSiteKey(), error).submit();
            }
            if (error != null || !left.isEmpty()) {
                UtilServer.runTask(clans, () -> UtilMessage.message(player, "clans.prefix.travel", "clans.travel.unavailable"));
            }
        });
    }

    /** Joins the crew of the head that was clicked, or opens the box of a place with several. */
    private @NotNull ActionResult crew(@NotNull Player player, @NotNull Access access, @NotNull ActionHandler.Context context) {
        final String place = String.valueOf(context.arg("place"));
        final String captain = String.valueOf(context.arg("captain"));
        if (captain.isEmpty()) {
            return refresh(player, access, place);
        }
        // Asked again, as the crew may have left, filled up or changed its course since the map was drawn
        final Optional<WaitingCrew> waiting = boarding.crewsFor(player).stream()
                .filter(crew -> crew.isJoinable() && crew.getDestination().id().equals(place)
                        && crew.getCaptain().getUniqueId().toString().equals(captain))
                .findFirst();
        if (waiting.isEmpty()) {
            return refresh(player, access, fan(context));
        }
        boarding.join(player, waiting.get());
        return ActionResult.close();
    }

    private static @NotNull String fan(@NotNull ActionHandler.Context context) {
        return String.valueOf(context.getState().get("fan"));
    }

    private @NotNull ActionResult refresh(@NotNull Player player, @NotNull Access access, @NotNull String fan) {
        return ActionResult.update(state -> state(player, access, fan).forEach(state::set));
    }

    /** @param fan the place whose crews are shown in a box, or nowhere */
    private @NotNull Map<String, Object> state(@NotNull Player player, @NotNull Access access, @NotNull String fan) {
        final Locale locale = player.locale();
        final Optional<MapPlace> here = destinations.standingOn(player);
        final Map<MapPlace, List<WaitingCrew>> crews = boarding.crewsFor(player).stream()
                .collect(Collectors.groupingBy(WaitingCrew::getDestination));
        final Map<String, Object> tips = new HashMap<>();
        final Map<String, Object> pins = new HashMap<>();
        for (MapPlace place : MapPlace.values()) {
            tips.put(place.id(), Translations.render(tip(player, access, place, here.orElse(null)), locale));
        }
        crews.forEach((place, waiting) -> pins.put(place.id(),
                waiting.size() == 1 ? head(player, waiting.getFirst()) : marker(player, place, waiting)));

        final Map<String, Object> state = new HashMap<>();
        state.put("here", here.map(MapPlace::id).orElse(NOWHERE));
        state.put("has_camp", destinations.campOf(player).isPresent());
        state.put("watchtower", access.isStaff() || destinations.hasWatchtower(player));
        state.put("lettered", Stream.of(MapPlace.values())
                .map(place -> PlainTextComponentSerializer.plainText().serialize(Translations.render(place.displayName(), locale)))
                .allMatch(MapNameElement::covers));
        state.put("tips", tips);
        state.put("pins", pins);
        // A box whose crews have all but one gone closes
        final List<WaitingCrew> fanned = fan.isEmpty() ? List.of() : crews.getOrDefault(MapPlace.byId(fan), List.of());
        state.put("fan", fanned.size() > 1 ? fan : NOWHERE);
        if (fanned.size() > 1) {
            state.put("fan_name", Translations.render(MapPlace.byId(fan).displayName(), locale));
            state.put("fan_rows", Math.ceilDiv(Math.min(fanned.size(), FAN), FAN_COLUMNS));
            state.put("fan_crews", fanned.stream().limit(FAN).map(crew -> head(player, crew)).toList());
        }
        return state;
    }

    /** What a place says under the mouse: how the player would get there, or why they can't. */
    private @NotNull Component tip(@NotNull Player player, @NotNull Access access, @NotNull MapPlace place, @Nullable MapPlace here) {
        final Optional<ShipDestination> course = access.getBerthId() == null ? Optional.empty()
                : destinations.courseTo(player, place);
        if (course.isPresent()) {
            return tooltip(place.displayName(), Translations.component("clans.map.own-ship"),
                    crossing(course.get().timingFrom(destinations.siteOf(player).orElse(null))));
        }
        if (directTo(player, access, place).isPresent()) {
            return tooltip(place.displayName(), Translations.component("clans.map.direct"));
        }
        return tooltip(place.displayName(), Translations.component(place == here ? "clans.map.here"
                : place == MapPlace.CAMP && destinations.campOf(player).isEmpty() ? "clans.map.camp.none"
                : "clans.map.unreachable"));
    }

    private static @NotNull Component crossing(@NotNull TransitTiming timing) {
        final Component shortest = Component.text(timing.getMinSeconds());
        return timing.getMinSeconds() == timing.getMaxSeconds()
                ? Translations.component("clans.map.crossing.exact", shortest)
                : Translations.component("clans.map.crossing.range", shortest, Component.text(timing.getMaxSeconds()));
    }

    /** One crew: its captain's head in a ring. */
    private @NotNull Map<String, Object> head(@NotNull Player player, @NotNull WaitingCrew crew) {
        final Component captain = Component.text(crew.getCaptain().getName());
        final Component name = crew.getDestination().displayName();
        final Component tip;
        if (crew.isClouded()) {
            tip = tooltip(captain, name, Translations.component("clans.map.clouds"));
        } else if (crew.getCrew().isFull()) {
            tip = tooltip(Translations.component("clans.crew.full", captain), name);
        } else {
            tip = tooltip(Translations.component("clans.map.crew.join", captain).color(crew.isClanmate() ? CLAN : ALLY),
                    Translations.component(crew.isClanmate() ? "clans.map.crew.clan" : "clans.map.crew.ally"), name);
        }
        return pin(player, crew, ring(crew), crew.getCaptain().getUniqueId().toString(), "", tip);
    }

    /** Several crews to one place: the first one's head and how many there are. */
    private @NotNull Map<String, Object> marker(@NotNull Player player, @NotNull MapPlace place, @NotNull List<WaitingCrew> crews) {
        final Component count = Component.text(crews.size());
        return pin(player, crews.getFirst(), ring(crews.getFirst()), "", String.valueOf(crews.size()),
                tooltip(place.displayName(), Translations.component("clans.map.crew.several", count)));
    }

    private static @NotNull Map<String, Object> pin(@NotNull Player player, @NotNull WaitingCrew crew, @NotNull String ring,
                                                    @NotNull String captain, @NotNull String count, @NotNull Component tip) {
        final Component face = CaptainHeads.face(crew.getCaptain(), player);
        return Map.of(
                "place", crew.getDestination().id(),
                "captain", captain,
                "ring", ring,
                "count", count,
                "head", crew.isJoinable() ? face : face.color(DIMMED),
                "tip", Translations.render(tip, player.locale()));
    }

    private static @NotNull String ring(@NotNull WaitingCrew crew) {
        return !crew.isJoinable() ? "full" : crew.isClanmate() ? "clan" : "ally";
    }

    private static @NotNull Component tooltip(@NotNull Component title, @NotNull Component... lines) {
        final TextComponent.Builder tooltip = Component.text().append(title);
        for (Component line : lines) {
            tooltip.appendNewline().append(line.color(NamedTextColor.GRAY));
        }
        return tooltip.build();
    }

    /** How the map was opened. */
    @Value
    private static class Access {
        /** The mooring of the ship it boards players on, or null for none. */
        @Nullable String berthId;
        boolean staff;
    }
}
