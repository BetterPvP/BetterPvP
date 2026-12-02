package me.mykindos.betterpvp.core.scene.behavior;

import me.mykindos.betterpvp.core.scene.SceneEntity;
import me.mykindos.betterpvp.core.scene.SceneObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A tag is a text display that floats over its owner and follows it")
class TagBehaviorTest {

    private final World world = mock(World.class);
    private final TextDisplay display = mock(TextDisplay.class);
    private final Entity body = mock(Entity.class);
    private final SceneEntity owner = mock(SceneEntity.class);

    @SuppressWarnings("unchecked")
    TagBehaviorTest() {
        when(owner.getEntity()).thenReturn(body);
        when(owner.isInitialized()).thenReturn(true);
        when(body.getWorld()).thenReturn(world);
        when(body.getHeight()).thenReturn(1.8);
        when(body.getLocation()).thenAnswer(invocation -> new Location(world, 0, 64, 0));
        when(display.isValid()).thenReturn(true);
        when(world.spawn(any(Location.class), eq(TextDisplay.class), any(Consumer.class)))
                .thenAnswer(invocation -> {
                    invocation.<Consumer<TextDisplay>>getArgument(2).accept(display);
                    return display;
                });
    }

    @Test
    @DisplayName("starting spawns the display above the head plus the offset, configured and not saved")
    void startingSpawnsTheDisplay() {
        final TagBehavior tag = new TagBehavior(owner, new Vector(0, 0.5, 0), d -> d.setShadowed(true));

        tag.start();

        final ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        verify(world).spawn(at.capture(), eq(TextDisplay.class), any(Consumer.class));
        assertEquals(66.5, at.getValue().getY(), 1e-9);
        verify(display).setPersistent(false);
        verify(display).setShadowed(true);
        assertSame(display, tag.getDisplay());
    }

    @Test
    @DisplayName("each tick moves the display with its owner, while it is valid and the anchor resolves")
    void tickingFollowsTheOwner() {
        final Location[] anchor = {new Location(world, 0, 70, 0)};
        final TagBehavior tag = new TagBehavior(owner, () -> anchor[0] == null ? null : anchor[0].clone(),
                new Vector(0, 1, 0), d -> { });
        tag.tick();
        tag.start();

        anchor[0] = new Location(world, 4, 70, 4);
        tag.tick();
        verify(display).teleport(new Location(world, 4, 71, 4));

        anchor[0] = null;
        tag.tick();
        when(display.isValid()).thenReturn(false);
        anchor[0] = new Location(world, 8, 70, 8);
        tag.tick();
        verify(display, times(1)).teleport(any(Location.class));
    }

    @Test
    @DisplayName("an owner that isn't in the world yet gets no tag, and stopping it does nothing")
    void noAnchorNoTag() {
        when(owner.isInitialized()).thenReturn(false);
        final TagBehavior tag = new TagBehavior(owner, new Vector(), d -> { });

        tag.start();
        tag.stop();

        verify(world, never()).spawn(any(Location.class), eq(TextDisplay.class), any(Consumer.class));
        assertNull(tag.getDisplay());
    }

    @Test
    @DisplayName("a nameplate is two centred tags, the name above the role")
    void nameplatesAreTwoTags() {
        TagBehavior.addNameplate(owner, "Smith", Component.text("Blacksmith"));

        final ArgumentCaptor<SceneBehavior> added = ArgumentCaptor.forClass(SceneBehavior.class);
        verify(owner, times(2)).addBehavior(added.capture());
        final List<SceneBehavior> tags = added.getAllValues();
        tags.forEach(SceneBehavior::start);

        final ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        verify(world, times(2)).spawn(at.capture(), eq(TextDisplay.class), any(Consumer.class));
        assertEquals(66.0, at.getAllValues().get(0).getY(), 1e-9);
        assertEquals(66.3, at.getAllValues().get(1).getY(), 1e-9);
        verify(display).text(Component.text("Blacksmith"));
        verify(display, times(2)).setBillboard(Display.Billboard.CENTER);
        verify(display, times(2)).setSeeThrough(true);
    }
}
