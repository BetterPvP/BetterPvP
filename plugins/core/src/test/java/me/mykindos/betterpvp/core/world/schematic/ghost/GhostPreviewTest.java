package me.mykindos.betterpvp.core.world.schematic.ghost;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A ghost is drawn from one glowing display per visible block, seen only by its viewer. Moving it moves the displays,
 * turning it redraws them, and its glow says whether it fits, as a whole or block by block.
 * <p>
 * MockBukkit can't hide a spawned entity from players, so the world here is a stand-in that hands out display mocks.
 */
@DisplayName("A ghost preview")
class GhostPreviewTest {

    private final World world = mock(World.class);
    private final Player viewer = mock(Player.class);
    private final Core core = mock(Core.class);
    /** Every display the world has spawned and not had removed, with where it now stands. */
    private final Map<BlockDisplay, Location> displays = new LinkedHashMap<>();
    private final Map<BlockDisplay, Color> glow = new HashMap<>();
    private final Map<BlockDisplay, BlockData> blocks = new HashMap<>();
    private GhostPreviews previews;
    /** Two blocks in a row along x, then one more on top of the first. */
    private Schematic shape;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        when(viewer.getUniqueId()).thenReturn(UUID.randomUUID());
        when(world.spawn(any(Location.class), eq(BlockDisplay.class), ArgumentMatchers.<Consumer<BlockDisplay>>any()))
                .thenAnswer(invocation -> spawn(invocation.getArgument(0), invocation.getArgument(2)));
        previews = new GhostPreviews(core);
        shape = new Schematic(2, 2, 1, List.of(
                new Schematic.PlacedBlock(0, 0, 0, Material.STONE.createBlockData()),
                new Schematic.PlacedBlock(1, 0, 0, Material.OAK_DOOR.createBlockData()),
                new Schematic.PlacedBlock(0, 1, 0, Material.GLASS.createBlockData())));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private BlockDisplay spawn(Location at, Consumer<BlockDisplay> setup) {
        final BlockDisplay display = mock(BlockDisplay.class);
        displays.put(display, at);
        doAnswer(invocation -> {
            displays.put(display, invocation.getArgument(0));
            return true;
        }).when(display).teleport(any(Location.class));
        doAnswer(invocation -> displays.remove(display)).when(display).remove();
        doAnswer(invocation -> glow.put(display, invocation.getArgument(0))).when(display).setGlowColorOverride(any());
        doAnswer(invocation -> blocks.put(display, invocation.getArgument(0))).when(display).setBlock(any());
        setup.accept(display);
        return display;
    }

    private Set<String> positions() {
        final Set<String> positions = new HashSet<>();
        displays.values().forEach(at -> positions.add(at.getBlockX() + "," + at.getBlockY() + "," + at.getBlockZ()));
        return positions;
    }

    private Location at(int x, int y, int z) {
        return new Location(world, x, y, z);
    }

    @Test
    @DisplayName("shows one glowing display per block, carrying the block, shown to the viewer alone")
    void shows() {
        final GhostPreview preview = previews.open(viewer, shape);
        assertTrue(displays.isEmpty(), "nothing shows until it is placed");

        preview.show(new Location(world, 10.7, 64.2, 10.1), 0);

        assertEquals(Set.of("10,64,10", "11,64,10", "10,65,10"), positions());
        final BlockDisplay stone = displays.keySet().iterator().next();
        assertEquals(Material.STONE, blocks.get(stone).getMaterial());
        assertEquals(GhostPreview.VALID, glow.get(stone));
        verify(stone).setVisibleByDefault(false);
        verify(stone).setPersistent(false);
        verify(stone).setGlowing(true);
        verify(stone).setBrightness(new Display.Brightness(15, 15));
        displays.keySet().forEach(display -> verify(viewer).showEntity(core, display));
        assertEquals(at(10, 64, 10), preview.getAnchor());
        assertEquals(0, preview.getQuarterTurns());
        assertEquals(3, preview.displayCount(0));
    }

    @Test
    @DisplayName("moving it moves the same displays, and showing it where it already is changes nothing")
    void moves() {
        final GhostPreview preview = previews.open(viewer, shape);
        preview.show(at(0, 64, 0), 0);
        final Set<BlockDisplay> before = Set.copyOf(displays.keySet());

        preview.show(new Location(world, 0.9, 64.5, 0.2), 4);
        displays.keySet().forEach(display -> verify(display, never()).teleport(any(Location.class)));

        preview.show(at(5, 70, 5), 0);

        assertEquals(Set.of("5,70,5", "6,70,5", "5,71,5"), positions());
        assertEquals(before, displays.keySet());
    }

    @Test
    @DisplayName("turning it draws it again, turned, with fresh displays")
    void turns() {
        final GhostPreview preview = previews.open(viewer, shape);
        preview.show(at(0, 64, 0), 0);
        final Set<BlockDisplay> before = Set.copyOf(displays.keySet());

        preview.show(at(0, 64, 0), 2);

        assertEquals(2, preview.getQuarterTurns());
        assertEquals(3, displays.size());
        assertTrue(displays.keySet().stream().noneMatch(before::contains));
        assertEquals(Set.of("0,64,0", "-1,64,0", "0,65,0"), positions());
    }

    @Test
    @DisplayName("glows red when it doesn't fit, or block by block where only some fit, and green again once it fits")
    void colours() {
        final GhostPreview preview = previews.open(viewer, shape);
        preview.show(at(0, 64, 0), 0);

        preview.setValid(false);
        assertFalse(preview.isValid());
        displays.keySet().forEach(display -> assertEquals(GhostPreview.INVALID, glow.get(display)));

        preview.tint(block -> block.getY() == 0);
        displays.forEach((display, where) ->
                assertEquals(where.getBlockY() == 64 ? GhostPreview.VALID : GhostPreview.INVALID, glow.get(display)));

        preview.setValid(false);
        displays.keySet().forEach(display -> assertEquals(GhostPreview.INVALID, glow.get(display)));

        preview.setValid(true);
        displays.keySet().forEach(display -> assertEquals(GhostPreview.VALID, glow.get(display)));
    }

    @Test
    @DisplayName("setting the colour it already has doesn't recolour it")
    void sameColour() {
        final GhostPreview preview = previews.open(viewer, shape);
        preview.show(at(0, 64, 0), 0);
        final BlockDisplay display = displays.keySet().iterator().next();
        final ArgumentCaptor<Color> colours = ArgumentCaptor.forClass(Color.class);

        preview.setValid(true);

        verify(display, atLeastOnce()).setGlowColorOverride(colours.capture());
        assertEquals(1, colours.getAllValues().size());
    }

    @Test
    @DisplayName("blocks buried inside solid blocks on every side aren't drawn")
    void hidesBuriedBlocks() {
        final List<Schematic.PlacedBlock> cube = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    cube.add(new Schematic.PlacedBlock(x, y, z, Material.STONE.createBlockData()));
                }
            }
        }
        final GhostPreview preview = previews.open(viewer, new Schematic(3, 3, 3, cube));

        preview.show(at(0, 64, 0), 0);

        assertEquals(26, displays.size());
        assertFalse(positions().contains("1,65,1"));
    }

    @Test
    @DisplayName("a player has one ghost at a time, and it goes when they hide it, open another or leave")
    void onePerPlayer() {
        final GhostPreview first = previews.open(viewer, shape);
        first.show(at(0, 64, 0), 0);

        first.hide();
        assertTrue(displays.isEmpty());
        assertNull(first.getAnchor());
        assertEquals(-1, first.getQuarterTurns());
        assertSame(first, previews.of(viewer).orElseThrow());

        first.show(at(0, 64, 0), 0);
        final GhostPreview second = previews.open(viewer, shape);
        assertNotSame(first, second);
        assertTrue(displays.isEmpty());
        assertSame(second, previews.of(viewer).orElseThrow());
        assertSame(viewer, second.getViewer());
        assertSame(shape, second.getSchematic());

        second.show(at(0, 64, 0), 1);
        previews.onQuit(new PlayerQuitEvent(viewer, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertTrue(displays.isEmpty());
        assertTrue(previews.of(viewer).isEmpty());
    }
}
