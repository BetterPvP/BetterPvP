package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.CanvasElement;
import me.mykindos.betterpvp.core.menu.dialog.CompiledDialog;
import me.mykindos.betterpvp.core.menu.dialog.DialogCanvas;
import me.mykindos.betterpvp.core.menu.dialog.DialogInputs;
import me.mykindos.betterpvp.core.menu.dialog.DialogSender;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiRegistry;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.Node;
import me.mykindos.betterpvp.core.menu.dialog.screen.RenderContext;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenDefinition;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextSpec;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextWrap;
import me.mykindos.betterpvp.core.utilities.Resources;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Rectangle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Both maps draw in every state and language, with every name in its place. */
class MapScreenFilesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final List<String> MAPS = List.of("clans:map_painted", "clans:map_chart");
    private static final Set<String> LETTERED = Set.of("en", "es", "fr", "nl", "de", "pl", "ms");
    /** The pixels a word's glow takes on its left and right, and the one the client adds. */
    private static final int GLOW = 8;

    private final List<CompiledDialog> shown = new ArrayList<>();
    private final Player player = mock(Player.class);
    private DialogSessions sessions;
    private GuiScreens screens;
    private int closed;

    @BeforeAll
    static void translations() {
        TranslationService.registerGlobalTranslator();
        TranslationService.translator().registerBundle(MapScreenFilesTest.class.getClassLoader(), "translations.clans");
    }

    @BeforeEach
    void setUp() throws IOException {
        final GuiRegistry registry = new GuiRegistry();
        WorldMap.register(registry);
        sessions = new DialogSessions(null, new DialogSender() {
            @Override
            public void show(Player target, CompiledDialog dialog) {
                shown.add(dialog);
            }

            @Override
            public void close(Player target) {
                closed++;
            }
        }, (ticks, task) -> { });
        screens = new GuiScreens(registry, sessions);
        final Map<String, String> files = new HashMap<>();
        for (String folder : List.of("gui", "translations")) {
            try (Stream<Path> paths = Files.walk(RESOURCES.resolve(folder))) {
                for (Path path : paths.filter(Files::isRegularFile).toList()) {
                    files.put(RESOURCES.relativize(path).toString().replace('\\', '/'), Files.readString(path));
                }
            }
        }
        screens.load("clans", files);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    }

    private static Map<String, Object> state(String fan, boolean open, boolean lettered) {
        final Map<String, Object> pins = new HashMap<>();
        final Map<String, Object> tips = new HashMap<>();
        for (MapPlace place : MapPlace.values()) {
            pins.put(place.id(), crew(place.id(), open ? "" : "3"));
            tips.put(place.id(), Component.text("Tip"));
        }
        return Map.of("fan", fan, "fan_name", "Name", "fan_rows", 3, "fan_crews", Collections.nCopies(WorldMap.FAN, crew(fan, "")),
                "pins", pins, "tips", tips, "here", open ? "camp" : "", "has_camp", open, "watchtower", open, "lettered", lettered);
    }

    private static Map<String, Object> crew(String place, String count) {
        return Map.of("place", place, "captain", "id", "ring", "ally", "count", count, "tip", Component.text("Tip"),
                "head", Component.object(ObjectContents.playerHead("Captain")));
    }

    private static String translated(String key, String language) {
        return PlainTextComponentSerializer.plainText().serialize(Translations.render(
                Translations.component(key, Component.text(20), Component.text(20)), Locale.of(language)));
    }

    @Test
    void bothMapsLoadAndValidate() {
        assertTrue(MAPS.stream().allMatch(map -> screens.definition(map) != null));
        assertEquals(List.of(), screens.validate());
    }

    /** AC5: a map draws whatever is chosen, and only a language in Latin letters gets the map's own lettering. */
    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void everyStateDrawsInEveryLanguage(String language) {
        when(player.locale()).thenReturn(Locale.of(language));
        final boolean lettered = Stream.of(MapPlace.values())
                .allMatch(place -> MapNameElement.covers(translated("clans.map." + place.id() + ".name", language)));
        assertEquals(LETTERED.contains(language), lettered);

        for (String map : MAPS) {
            for (String fan : List.of("", "camp", "spawn", "veloran", "near", "far", "outer")) {
                for (boolean open : List.of(true, false)) {
                    screens.open(player, map, state(fan, open, lettered), Map.of());
                    final String body = shown.getLast().getBody().toString();
                    assertEquals(lettered, body.contains("betterpvp:map/") || body.contains("value=\"map/"), map + " " + fan);
                    // The head of every place's crew, or a full box, which can hide other places
                    final int heads = body.split("ObjectComponentImpl", -1).length - 1;
                    assertTrue(fan.isEmpty() ? heads == 6 : heads >= WorldMap.FAN, map + " " + fan + " draws " + heads);
                }
            }
        }
    }

    /** AC5: a lettered name stays between the edges its place gives it. */
    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "fr", "nl", "de", "pl", "ms"})
    void letteredNamesFitTheirPlaces(String language) {
        when(player.locale()).thenReturn(Locale.of(language));
        final List<Node.Custom> names = new ArrayList<>();
        MAPS.forEach(map -> screens.definition(map).getComponents().values().forEach(component -> collect(component.getElements(), names)));
        assertEquals(2 * MapPlace.values().length, names.size());

        final List<String> problems = new ArrayList<>();
        for (Node.Custom name : names) {
            final DialogCanvas canvas = new DialogCanvas(460, 268);
            final RenderContext context = mock(RenderContext.class);
            when(context.getCanvas()).thenReturn(canvas);
            when(context.getPlayer()).thenReturn(player);
            when(context.text(any(TextSpec.class))).thenAnswer(call -> {
                final String key = call.getArgument(0, TextSpec.class).getKey();
                return Component.text(key == null ? "Tip" : translated(key, language));
            });
            new MapNameElement().render(name, context);

            final int left = ((Number) name.getProperties().get("left")).intValue();
            final int right = ((Number) name.getProperties().get("right")).intValue();
            for (CanvasElement word : canvas.getElements()) {
                if (word.getX() + 3 < left || word.getX() + 3 + word.getWidth() - GLOW > right) {
                    problems.add(name.getProperties() + " reaches from " + (word.getX() + 3) + " to "
                            + (word.getX() + 3 + word.getWidth() - GLOW));
                }
            }
        }
        assertEquals(List.of(), problems);
    }

    /** The client doesn't say where a click was, so the box with a place's crews stands beside the marker that opens it. */
    @ParameterizedTest
    @ValueSource(strings = {"clans:map_painted", "clans:map_chart"})
    void theBoxOfAPlaceOpensBesideItsMarker(String map) {
        final ScreenDefinition screen = screens.definition(map);
        final Node.Switch fans = screen.getElements().stream().filter(Node.Switch.class::isInstance).map(Node.Switch.class::cast)
                .findFirst().orElseThrow();
        assertEquals(MapPlace.values().length, fans.getCases().size());
        for (MapPlace place : MapPlace.values()) {
            final Node.Use marker = uses(screen.getComponents().get(place.id() + "_pin").getElements(), "map_crews").getFirst();
            final Rectangle clicked = new Rectangle(marker.getX(), marker.getY(), 28, 16);
            assertFalse(uses(fans.getCases().get(place.id()), place.id() + "_pin").isEmpty(), "the marker stays beside its box");
            for (int rows = 1; rows <= 3; rows++) {
                final Node.Use box = uses(fans.getCases().get(place.id()), "crews_" + rows).getFirst();
                final Node.Button card = screen.getComponents().get("crews_" + rows).getElements().stream()
                        .filter(Node.Button.class::isInstance).map(Node.Button.class::cast).findFirst().orElseThrow();
                final Rectangle shown = new Rectangle(box.getX(), box.getY(), card.getWidth(), card.getHeight());
                final String what = map + " " + place + " with " + rows + " rows";
                assertFalse(shown.intersects(clicked), what + " covers its marker");
                clicked.grow(20, 20);
                assertTrue(shown.intersects(clicked), what + " is far from its marker");
                clicked.grow(-20, -20);
                assertTrue(new Rectangle(screen.getCanvasWidth(), screen.getCanvasHeight()).contains(shown), what + " leaves the map");
                assertEquals(0, (shown.y + ((Node.Repeat) screen.getComponents().get("crews_" + rows).getElements().getFirst()).getLayout().getY() + 2) % 9,
                        what + ": a head can't be moved down within its line of text");
            }
        }
    }

    /** While a box is open, islands and markers around and under it don't react, and a click on them closes it. */
    @ParameterizedTest
    @ValueSource(strings = {"clans:map_painted", "clans:map_chart"})
    void aClickBesideTheBoxClosesIt(String map) {
        when(player.locale()).thenReturn(Locale.ENGLISH);
        final List<String> called = new ArrayList<>();
        for (MapPlace place : MapPlace.values()) {
            for (int rows = 1; rows <= 3; rows++) {
                final Map<String, Object> state = new HashMap<>(state(place.id(), true, true));
                state.put("fan_rows", rows);
                state.put("fan_crews", List.of(crew(place.id(), "")));
                screens.open(player, map, state, Map.of(
                        "sail", context -> { called.add("sail"); return ActionResult.none(); },
                        "crew", context -> { called.add("crew"); return ActionResult.none(); }));
                final String what = map + " " + place + " with " + rows + " rows";
                final Component body = shown.getLast().getBody();
                assertEquals(2, body.children().stream().filter(text -> text.hoverEvent() != null).count(),
                        what + ": only the ring and the head in the box react to the mouse");

                assertTrue(sessions.handle(player, ((ClickEvent.Payload.Custom) body.clickEvent().payload()).key(), DialogInputs.EMPTY));
                assertEquals("", screens.state(player).get("fan"), what);
            }
        }
        assertEquals(List.of(), called);
    }

    private static List<Node.Use> uses(List<Node> nodes, String component) {
        return nodes.stream().flatMap(node -> switch (node) {
            case Node.Use use -> use.getComponent().equals(component) ? Stream.of(use) : Stream.empty();
            case Node.When when -> Stream.of(when.getThen(), when.getOtherwise()).flatMap(children -> uses(children, component).stream());
            case Node.Switch choice -> choice.getCases().values().stream().flatMap(children -> uses(children, component).stream());
            default -> Stream.empty();
        }).toList();
    }

    /** The client's own OK does nothing, so both maps bring one that closes, next to the switch to the other map. */
    @ParameterizedTest
    @ValueSource(strings = {"clans:map_painted", "clans:map_chart"})
    void theFooterSwitchesMapsAndCloses(String map) {
        when(player.locale()).thenReturn(Locale.ENGLISH);
        final List<String> switched = new ArrayList<>();
        screens.open(player, map, state("", true, true), Map.of("switch", context -> {
            switched.add(map);
            return ActionResult.none();
        }));

        final CompiledDialog.Button other = shown.getLast().getButtons().getFirst();
        assertEquals(1, shown.getLast().getButtons().size(), "a single button shares the footer with OK");
        assertTrue(sessions.handle(player, other.getAction(), DialogInputs.EMPTY));
        assertEquals(List.of(map), switched);
        assertEquals(0, closed);

        final CompiledDialog.Button ok = shown.getLast().getExit();
        assertEquals("gui.ok", ((TranslatableComponent) ok.getLabel()).key(), "the client's own word");
        assertTrue(sessions.handle(player, ok.getAction(), DialogInputs.EMPTY));
        assertEquals(1, closed);
        assertFalse(sessions.isOpen(player.getUniqueId()));
    }

    /** A Turkish client gets the English names, whose i would become a letter the fonts lack. */
    @Test
    void capitalsStayInTheLettersTheFontsHave() {
        when(player.locale()).thenReturn(Locale.of("tr", "TR"));
        screens.open(player, "clans:map_painted", state("", true, true), Map.of());

        assertFalse(shown.getLast().getBody().toString().contains("\u0130"));
    }

    /** AC5 */
    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "ar", "fr", "nl", "de", "pl", "ru", "zh", "ja", "ko", "ms"})
    void titlesAndLabelsHoldTheirText(String language) {
        final List<String> problems = new ArrayList<>();
        fits(problems, "clans.map.title", language, Resources.Font.UI_LARGE, 200, 1);
        fits(problems, "clans.map.title", language, Resources.Font.UI, 108, 1);
        fits(problems, "clans.map.painted", language, Resources.Font.UI, 112, 1);
        fits(problems, "clans.map.chart", language, Resources.Font.UI, 112, 1);
        for (MapPlace place : MapPlace.values()) {
            fits(problems, "clans.map." + place.id() + ".name", language, Resources.Font.UI, 108, 1);
        }
        assertEquals(List.of(), problems);
    }

    private static void fits(List<String> problems, String key, String language, Key font, int width, int lines) {
        final String text = translated(key, language);
        final List<Component> wrapped = TextWrap.lines(Component.text(text).font(font), width, 0, Locale.of(language));
        if (text.equals(key) || wrapped.size() > lines || wrapped.toString().contains("...")) {
            problems.add(key + " does not fit " + lines + " lines of " + width + " px: " + text);
        }
    }

    private static void collect(List<Node> nodes, List<Node.Custom> names) {
        for (Node node : nodes) {
            switch (node) {
                case Node.Custom custom -> names.add(custom);
                case Node.When when -> {
                    collect(when.getThen(), names);
                    collect(when.getOtherwise(), names);
                }
                case Node.Switch choice -> choice.getCases().values().forEach(children -> collect(children, names));
                default -> { }
            }
        }
    }
}
