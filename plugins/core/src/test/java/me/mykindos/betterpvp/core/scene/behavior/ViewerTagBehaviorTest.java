package me.mykindos.betterpvp.core.scene.behavior;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("A viewer tag says something of its own to each player")
class ViewerTagBehaviorTest {

    private final Map<PlayerMock, Component> says = new HashMap<>();
    private World world;
    private PlayerMock ann;
    private PlayerMock ben;
    private ViewerTagBehavior tag;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        final Plugin plugin = MockBukkit.createMockPlugin();
        world = server.addSimpleWorld("dock");
        ann = server.addPlayer("Ann");
        ben = server.addPlayer("Ben");
        ann.teleport(new Location(world, 0, 64, 0));
        ben.teleport(new Location(world, 90, 64, 0));
        tag = new ViewerTagBehavior(plugin, () -> new Location(world, 0, 70, 0), new Vector(0, 1, 0), says::get,
                display -> display.setShadowed(false));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void second() {
        for (int tick = 0; tick < 20; tick++) {
            tag.tick();
        }
    }

    private Collection<TextDisplay> displays() {
        return world.getEntitiesByClass(TextDisplay.class);
    }

    @Test
    @DisplayName("a player with nothing to read gets no display, and each other player one that only they see")
    void eachViewerHasTheirOwn() {
        says.put(ben, Component.text("for Ben"));
        second();

        final TextDisplay display = displays().iterator().next();
        assertEquals(1, displays().size());
        assertEquals(Component.text("for Ben"), display.text());
        assertEquals(71, display.getLocation().getY());
        assertFalse(display.isShadowed());
        assertTrue(ben.canSee(display));
        assertFalse(ann.canSee(display));
    }

    @Test
    @DisplayName("the display follows what there is to say, and goes when there is nothing more")
    void theTextKeepsUp() {
        says.put(ann, Component.text("one"));
        second();
        final TextDisplay display = displays().iterator().next();

        says.put(ann, Component.text("two"));
        second();
        assertSame(display, displays().iterator().next());
        assertEquals(Component.text("two"), display.text());

        says.clear();
        second();
        assertTrue(displays().isEmpty());

        says.put(ann, Component.text("three"));
        second();
        tag.stop();
        assertTrue(displays().isEmpty());
    }
}
