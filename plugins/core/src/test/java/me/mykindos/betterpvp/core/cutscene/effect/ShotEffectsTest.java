package me.mykindos.betterpvp.core.cutscene.effect;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cutscene.Cutscene;
import me.mykindos.betterpvp.core.cutscene.CutsceneSession;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What a shot can do while it is on screen: run code, show a subtitle, play a sound, or point at something. */
class ShotEffectsTest {

    private ServerMock server;
    private PlayerMock viewer;
    private CutsceneSession session;
    private MockedStatic<JavaPlugin> plugins;
    private Core core;
    // MockBukkit's displays can't be hidden by default, so the pointer spawns a mock into a mock world
    private final World pointerWorld = mock(World.class);
    private final ItemDisplay display = mock(ItemDisplay.class);
    private final AtomicReference<Location> spawnedAt = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        viewer = server.addPlayer();
        session = new CutsceneSession(viewer.getUniqueId(), Cutscene.builder("tour").build(), false);
        // The pointer looks Core up by class to own its task and its visibility, which a test server can't do
        core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        plugins = mockStatic(JavaPlugin.class);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        when(display.isValid()).thenReturn(true);
        when(display.getTransformation()).thenReturn(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(1, 1, 1), new Quaternionf()));
        when(pointerWorld.spawn(any(Location.class), eq(ItemDisplay.class), ArgumentMatchers.<Consumer<ItemDisplay>>any()))
                .thenAnswer(invocation -> {
                    spawnedAt.set(invocation.getArgument(0));
                    invocation.<Consumer<ItemDisplay>>getArgument(2).accept(display);
                    return display;
                });
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    void codeRunsOnEnterAndExitForAViewerStillOnline() {
        final List<String> calls = new ArrayList<>();
        final ShotEffect effect = ShotEffects.run(player -> calls.add("in " + player.getName()),
                player -> calls.add("out " + player.getName()));
        final ShotEffect enterOnly = ShotEffects.run(player -> calls.add("only"));

        effect.enter(session);
        enterOnly.enter(session);
        enterOnly.exit(session);
        effect.exit(session);
        final CutsceneSession gone = new CutsceneSession(UUID.randomUUID(), Cutscene.builder("tour").build(), false);
        effect.enter(gone);
        effect.exit(gone);

        assertEquals(List.of("in " + viewer.getName(), "only", "out " + viewer.getName()), calls);
    }

    @Test
    void aSubtitleStaysUpForTheShotAndClearsAfter() {
        final Player player = mock(Player.class);
        final CutsceneSession watching = watching(player);
        final ShotEffect subtitle = ShotEffects.subtitle(Component.text("The harbour"));

        subtitle.enter(watching);
        final ArgumentCaptor<Title> shown = ArgumentCaptor.forClass(Title.class);
        verify(player).showTitle(shown.capture());
        assertEquals(Component.empty(), shown.getValue().title());
        assertEquals(Component.text("The harbour"), shown.getValue().subtitle());
        assertTrue(shown.getValue().times().stay().toMinutes() >= 10, "it lasts until the shot ends, not a few seconds");

        subtitle.exit(watching);
        verify(player).clearTitle();
    }

    @Test
    void aSoundPlaysToTheViewerOnEnter() {
        final SoundEffect sound = mock(SoundEffect.class);

        ShotEffects.sound(sound).enter(session);

        verify(sound).play(viewer);
    }

    @Test
    void aPointerFloatsAboveItsTargetSeenOnlyByTheViewer() {
        final Player player = mock(Player.class);
        final ShotEffect pointer = ShotEffects.pointer(new Location(pointerWorld, 5, 64, 5), new ItemStack(Material.ARROW));

        pointer.enter(watching(player));

        assertEquals(66.4, spawnedAt.get().getY(), 1e-9);
        verify(display).setItemStack(new ItemStack(Material.ARROW));
        verify(display).setVisibleByDefault(false);
        verify(display).setPersistent(false);
        verify(display).setBillboard(Display.Billboard.FIXED);
        verify(player).showEntity(core, display);
    }

    @Test
    void aPointerBobsSpinsAndFollowsAMovingTarget() {
        final AtomicReference<Location> target = new AtomicReference<>(new Location(pointerWorld, 5, 64, 5));
        final ShotEffect pointer = new PointerEffect(target::get, new ItemStack(Material.ARROW), 2, 0.5, 90);
        pointer.enter(watching(mock(Player.class)));

        target.set(new Location(pointerWorld, 20, 64, 20));
        server.getScheduler().performTicks(2);

        final ArgumentCaptor<Location> moved = ArgumentCaptor.forClass(Location.class);
        verify(display).teleport(moved.capture());
        assertEquals(20, moved.getValue().getX(), 1e-9);
        assertEquals(66 + Math.sin(0.2) * 0.5, moved.getValue().getY(), 1e-9);
        final ArgumentCaptor<Transformation> spun = ArgumentCaptor.forClass(Transformation.class);
        verify(display).setTransformation(spun.capture());
        assertEquals(new Quaternionf().rotationY((float) Math.toRadians(0.1 * 90)), spun.getValue().getLeftRotation());

        target.set(null);
        server.getScheduler().performTicks(2);
        verify(display).teleport(any(Location.class));
    }

    @Test
    void aPointerThatDoesNotSpinOnlyBobs() {
        new PointerEffect(() -> new Location(pointerWorld, 5, 64, 5), new ItemStack(Material.ARROW), 2, 0.5, 0)
                .enter(watching(mock(Player.class)));

        server.getScheduler().performTicks(2);

        verify(display).teleport(any(Location.class));
        verify(display, never()).setTransformation(any());
    }

    @Test
    void exitingRemovesThePointerAndStopsItsTask() {
        final CutsceneSession watching = watching(mock(Player.class));
        final ShotEffect pointer = ShotEffects.pointer(new Location(pointerWorld, 5, 64, 5), new ItemStack(Material.ARROW));
        pointer.enter(watching);

        pointer.exit(watching);
        pointer.exit(watching);
        server.getScheduler().performTicks(4);

        verify(display).remove();
        verify(display, never()).teleport(any(Location.class));
    }

    @Test
    void aPointerWhoseDisplayWentAwayStopsByItself() {
        new PointerEffect(() -> new Location(pointerWorld, 5, 64, 5), new ItemStack(Material.ARROW), 2)
                .enter(watching(mock(Player.class)));
        when(display.isValid()).thenReturn(false);

        server.getScheduler().performTicks(4);

        verify(display, never()).teleport(any(Location.class));
        assertTrue(server.getScheduler().getPendingTasks().isEmpty());
    }

    @Test
    void aPointerWithNothingToPointAtShowsNothing() {
        new PointerEffect(() -> null, new ItemStack(Material.ARROW), 2).enter(session);
        new PointerEffect(() -> new Location(null, 0, 0, 0), new ItemStack(Material.ARROW), 2).enter(session);
        final CutsceneSession gone = new CutsceneSession(UUID.randomUUID(), Cutscene.builder("tour").build(), false);
        ShotEffects.pointer(new Location(pointerWorld, 5, 64, 5), new ItemStack(Material.ARROW)).enter(gone);

        assertNull(spawnedAt.get());
    }

    /** A session whose viewer is the given player, for checks MockBukkit's player can't record. */
    private static CutsceneSession watching(Player player) {
        final CutsceneSession watching = mock(CutsceneSession.class);
        when(watching.getPlayer()).thenReturn(player);
        when(watching.getViewerId()).thenReturn(UUID.randomUUID());
        return watching;
    }
}
