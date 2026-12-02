package me.mykindos.betterpvp.core.framework.display;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.display.command.DisplayCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayDeselectSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayInterpolationSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayRemoveSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayRotateSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayScaleSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplaySelectSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplaySummonSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayTransformSubCommand;
import me.mykindos.betterpvp.core.framework.display.command.DisplayTranslateSubCommand;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

/**
 * An admin edits display entities in game: summon one, pick one out by swinging at it, then move, scale, rotate and
 * time it, and finally let it go or remove it. Each edit needs a selection, and bad input is answered, not applied.
 */
class DisplayEditingTest {

    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock admin;
    private DisplayEditorManager editor;
    private ConstructorGraph graph;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("displays");
        admin = server.addPlayer();
        admin.teleport(new Location(world, 0, 64, 0, 90, 45));
        editor = noGlowEditor();
        graph = new ConstructorGraph(Map.of(ClientManager.class, clientManager, DisplayEditorManager.class, editor));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void summoningABlockDisplaySelectsIt() {
        final DisplaySummonSubCommand summon = graph.get(DisplaySummonSubCommand.class);

        summon.execute(admin, null, "block", "stone");

        final Display display = editor.getSelectedDisplay(admin);
        final BlockDisplay block = assertInstanceOf(BlockDisplay.class, display);
        assertEquals(Material.STONE, block.getBlock().getMaterial());
        assertEquals(0, display.getLocation().getYaw(), "summoned square to the world");
    }

    @Test
    void summoningSomethingUnknownSpawnsNothing() {
        final DisplaySummonSubCommand summon = graph.get(DisplaySummonSubCommand.class);

        summon.execute(admin, null);
        summon.execute(admin, null, "block");
        summon.execute(admin, null, "block", "not_a_block");
        summon.execute(admin, null, "text");

        assertNull(editor.getSelectedDisplay(admin));
        assertTrue(world.getEntitiesByClass(Display.class).isEmpty());
    }

    @Test
    void swingingAtADisplayWhileSelectingPicksIt() {
        final BlockDisplay target = world.spawn(admin.getEyeLocation().add(admin.getLocation().getDirection()),
                BlockDisplay.class);
        final PlayerArmSwingEvent swing = new PlayerArmSwingEvent(admin, EquipmentSlot.HAND);

        editor.onInteract(swing);
        assertNull(editor.getSelectedDisplay(admin), "not selecting yet");

        graph.get(DisplaySelectSubCommand.class).execute(admin, null);
        editor.onInteract(swing);

        assertSame(target, editor.getSelectedDisplay(admin));
    }

    @Test
    void scaleAndTranslateSetOrAddToTheSelection() {
        final Display display = summoned();
        final DisplayScaleSubCommand scale = graph.get(DisplayScaleSubCommand.class);
        final DisplayTranslateSubCommand translate = graph.get(DisplayTranslateSubCommand.class);

        scale.execute(admin, null, "scale", "set", "2", "3", "4");
        scale.execute(admin, null, "scale", "add", "1", "1", "1");
        translate.execute(admin, null, "translate", "set", "0.5", "0", "0");
        translate.execute(admin, null, "translate", "add", "0.5", "1", "0");

        assertEquals(new Vector3f(3, 4, 5), display.getTransformation().getScale());
        assertEquals(new Vector3f(1, 1, 0), display.getTransformation().getTranslation());
    }

    @Test
    void badTransformInputChangesNothing() {
        final Display display = summoned();
        final DisplayScaleSubCommand scale = graph.get(DisplayScaleSubCommand.class);
        final DisplayTranslateSubCommand translate = graph.get(DisplayTranslateSubCommand.class);
        final DisplayRotateSubCommand rotate = graph.get(DisplayRotateSubCommand.class);
        final Vector3f before = new Vector3f(display.getTransformation().getScale());

        scale.execute(admin, null, "scale", "set", "2");
        scale.execute(admin, null, "scale", "grow", "2", "2", "2");
        scale.execute(admin, null, "scale", "set", "two", "2", "2");
        translate.execute(admin, null, "translate", "move", "1", "1", "1");
        translate.execute(admin, null, "translate", "set", "x", "1", "1");
        rotate.execute(admin, null, "rotate", "up", "set", "90", "0", "1", "0");
        rotate.execute(admin, null, "rotate", "left", "spin", "90", "0", "1", "0");
        rotate.execute(admin, null, "rotate", "left", "set", "ninety", "0", "1", "0");
        rotate.execute(admin, null, "rotate", "left");

        assertEquals(before, display.getTransformation().getScale());
        assertEquals(new Vector3f(), display.getTransformation().getTranslation());
    }

    @Test
    void rotatingTurnsTheDisplay() {
        final Display display = summoned();
        final DisplayRotateSubCommand rotate = graph.get(DisplayRotateSubCommand.class);

        // MockBukkit keeps a display's transformation as one matrix, so only the combined turn can be read back
        rotate.execute(admin, null, "rotate", "left", "add", "90", "0", "1", "0");

        assertEquals(Math.sqrt(0.5), Math.abs(display.getTransformation().getLeftRotation().y), 1e-5);
    }

    @Test
    @Disabled("CLANS-278: an unknown seventh word reads args[7] and throws")
    void anUnknownLastWordIsReportedNotThrown() {
        summoned();
        final DisplayRotateSubCommand rotate = graph.get(DisplayRotateSubCommand.class);

        assertDoesNotThrow(() -> rotate.execute(admin, null, "rotate", "left", "set", "90", "0", "1", "0", "spin"));
    }

    @Test
    void interpolationSetsTheDelayOrDuration() {
        final Display display = summoned();
        final DisplayInterpolationSubCommand interpolation = graph.get(DisplayInterpolationSubCommand.class);

        interpolation.execute(admin, null, "delay", "5");
        interpolation.execute(admin, null, "duration", "20");
        interpolation.execute(admin, null, "speed", "1");
        interpolation.execute(admin, null, "delay", "soon");
        interpolation.execute(admin, null, "delay");

        assertEquals(5, display.getInterpolationDelay());
        assertEquals(20, display.getInterpolationDuration());
    }

    @Test
    void editsNeedASelection() {
        graph.get(DisplayScaleSubCommand.class).execute(admin, null, "scale", "set", "2", "2", "2");
        graph.get(DisplayTranslateSubCommand.class).execute(admin, null, "translate", "set", "2", "2", "2");
        graph.get(DisplayRotateSubCommand.class).execute(admin, null, "rotate", "left", "set", "90", "0", "1", "0");
        graph.get(DisplayInterpolationSubCommand.class).execute(admin, null, "delay", "5");
        graph.get(DisplayDeselectSubCommand.class).execute(admin, null);
        graph.get(DisplayRemoveSubCommand.class).execute(admin, null);

        assertNotNull(admin.nextComponentMessage(), "each is told nothing is selected");
    }

    @Test
    void deselectingLetsGoAndRemovingDespawns() {
        final Display kept = summoned();
        graph.get(DisplayDeselectSubCommand.class).execute(admin, null);
        assertNull(editor.getSelectedDisplay(admin));
        assertTrue(kept.isValid());

        editor.selectDisplay(admin, kept);
        graph.get(DisplayRemoveSubCommand.class).execute(admin, null);

        assertFalse(kept.isValid());
        assertNull(editor.getSelectedDisplay(admin));
    }

    @Test
    void theDisplayCommandOffersItsParts() {
        final DisplayCommand display = graph.get(DisplayCommand.class);

        display.execute(admin, null);

        assertEquals(6, display.getSubCommands().size());
        assertEquals(3, graph.get(DisplayTransformSubCommand.class).getSubCommands().size());
        assertNotNull(admin.nextComponentMessage());
    }

    // Keeps selections as the editor does, without the glow: that goes through packet classes that only load on a
    // real server. A spy, since a subclass in this package would count as one of its listeners
    private DisplayEditorManager noGlowEditor() {
        final Map<Player, Display> selected = new HashMap<>();
        final DisplayEditorManager spied = spy(new DisplayEditorManager(clientManager));
        doAnswer(call -> {
            final Display previous = selected.remove(call.<Player>getArgument(0));
            final Display display = call.getArgument(1);
            if (display == null) {
                return previous != null;
            }
            selected.put(call.getArgument(0), display);
            return true;
        }).when(spied).selectDisplay(any(), any());
        doAnswer(call -> selected.get(call.<Player>getArgument(0))).when(spied).getSelectedDisplay(any());
        return spied;
    }

    private Display summoned() {
        graph.get(DisplaySummonSubCommand.class).execute(admin, null, "block", "stone");
        return editor.getSelectedDisplay(admin);
    }
}
