package me.mykindos.betterpvp.core.cutscene.command;

import me.mykindos.betterpvp.core.cutscene.Cutscene;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.cutscene.CutsceneRegistry;
import me.mykindos.betterpvp.core.cutscene.CutsceneValidator;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The admin command for playing, inspecting and checking cutscenes. */
class CutsceneCommandTest {

    private final CutsceneManager manager = mock(CutsceneManager.class);
    private final CutsceneRegistry registry = registry();
    private final CameraMarkers markers = mock(CameraMarkers.class);
    private final CutsceneViewStore views = mock(CutsceneViewStore.class);
    private final CutsceneValidator validator = mock(CutsceneValidator.class);
    private final CutsceneCommand command = new CutsceneCommand(manager, registry, markers, views, validator);
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        registry.register("tour", "Harbour Tour", viewer -> Cutscene.builder("tour")
                .camera(camera -> camera.shot("gate", shot -> shot.cut()).shot("dock", shot -> shot.cut()))
                .build());
        registry.register("intro", "Intro", viewer -> Cutscene.builder("intro").build());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void withNothingOrAnUnknownWordItShowsUsage() {
        run();
        run("dance");
        run("play");
        run("from", "tour");
        run("forget");

        final List<String> said = said();
        assertEquals(5, said.size());
        assertTrue(said.getFirst().contains("/cutscene <play|from"), said.getFirst());
        assertTrue(said.get(2).contains("/cutscene play <id>"));
        assertTrue(said.get(3).contains("/cutscene from <id> <beat>"));
        assertTrue(said.get(4).contains("/cutscene forget <id>"));
    }

    @Test
    void playStartsTheCutsceneAndSaysSoWhenItCannot() {
        when(manager.start(player, "tour")).thenReturn(true);

        run("play", "tour");
        run("play", "missing");

        assertEquals(List.of("Cutscene> Could not start missing."), said());
    }

    @Test
    void fromStartsAtANamedBeat() {
        when(manager.start(eq(player), any(Cutscene.class))).thenReturn(true);

        run("from", "missing", "gate");
        run("from", "intro", "gate");
        run("from", "tour", "pier");
        run("FROM", "tour", "dock");

        assertEquals(List.of("Cutscene> No cutscene called missing.", "Cutscene> intro has no beat called gate.",
                "Cutscene> tour has no beat called pier."), said());
        verify(manager).jumpTo(player, "dock");
    }

    @Test
    void markersAreListedInOrder() {
        when(markers.ids(player.getWorld())).thenReturn(Set.of());
        run("markers");
        when(markers.ids(player.getWorld())).thenReturn(Set.of("gate", "dock"));
        run("markers");

        assertEquals(List.of("Cutscene> This world declares no camera markers.",
                "Cutscene> 2 camera marker(s) in this world:", "Cutscene>  - dock", "Cutscene>  - gate"), said());
    }

    @Test
    void listShowsEachCutsceneAndWhetherItWasSeen() {
        when(views.hasSeen(player.getUniqueId(), "tour")).thenReturn(true);

        run("list");

        assertEquals(List.of("Cutscene> tour - Harbour Tour (seen)", "Cutscene> intro - Intro "), said());
    }

    @Test
    void listWithNothingRegisteredSaysSo() {
        new CutsceneCommand(manager, registry(), markers, views, validator).execute(player, null, "list");

        assertEquals(List.of("Cutscene> Nothing has registered a cutscene."), said());
    }

    @Test
    void stopOnlyStopsSomeoneWatching() {
        run("stop");
        verify(manager, never()).stop(player);

        when(manager.isWatching(player)).thenReturn(true);
        run("stop");

        verify(manager).stop(player);
        assertEquals(List.of("Cutscene> You are not watching anything."), said());
    }

    @Test
    void reloadAndForgetDoWhatTheySay() {
        run("reload");
        run("forget", "tour");

        verify(markers).invalidate(player.getWorld());
        verify(views).forget(player.getUniqueId(), "tour");
        assertEquals(List.of("Cutscene> Re-read camera markers for " + player.getWorld().getName() + ".",
                "Cutscene> tour will play as a first viewing again."), said());
    }

    @Test
    void validateReportsEachProblemOrThatAllIsWell() {
        when(validator.validate(any(Cutscene.class), eq(player.getWorld()))).thenReturn(new ArrayList<>());
        run("validate");
        run("validate", "missing");
        when(validator.validate(any(Cutscene.class), eq(player.getWorld())))
                .thenReturn(new ArrayList<>(List.of("beat 'gate' has no marker")));
        run("validate", "tour");

        assertEquals(List.of("Cutscene> 2 cutscene(s) check out in this world.", "Cutscene> Nothing to validate.",
                "Cutscene> tour - beat 'gate' has no marker"), said());
    }

    @Test
    void tabCompletionOffersWordsThenIdsThenBeats() {
        assertEquals(List.of("play"), command.processTabComplete(player, new String[]{"PL"}));
        assertEquals(List.of("tour"), command.processTabComplete(player, new String[]{"play", "t"}));
        assertEquals(List.of("gate"), command.processTabComplete(player, new String[]{"from", "tour", "g"}));
        assertEquals(List.of(), command.processTabComplete(player, new String[]{"from", "intro", ""}));
        assertEquals(List.of(), command.processTabComplete(server.getConsoleSender(), new String[]{"from", "tour", ""}));
        assertEquals(List.of(), command.processTabComplete(player, new String[]{"from", "tour", "gate", ""}));
    }

    /** Dagger builds the registry through a package-private constructor. */
    private static CutsceneRegistry registry() {
        try {
            final Constructor<CutsceneRegistry> constructor = CutsceneRegistry.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void run(String... args) {
        command.execute(player, null, args);
    }

    private List<String> said() {
        final List<String> lines = new ArrayList<>();
        Component next;
        while ((next = player.nextComponentMessage()) != null) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(next));
        }
        return lines;
    }
}
