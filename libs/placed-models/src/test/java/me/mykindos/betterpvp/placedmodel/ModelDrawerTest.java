package me.mykindos.betterpvp.placedmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import dev.brauw.golem.api.Animations;
import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.ModelsLoadedEvent;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.PlayingAnimation;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Animation;
import java.util.List;
import java.util.Optional;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Marker;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.Logger;

@DisplayName("Placed models that Golem draws")
class ModelDrawerTest {

    private final Forma forma = mock(Forma.class);
    private final Logger logger = mock(Logger.class);
    private final Animations animations = mock(Animations.class);
    private Location at;
    private Plugin plugin;

    @BeforeEach
    void boot() {
        at = new Location(MockBukkit.mock().addSimpleWorld("world"), 1.5, 5, -2.25, 135, 0);
        plugin = MockBukkit.createMockPlugin();
        MockBukkit.getMock().getPluginManager().registerEvents(new ModelDrawer(() -> forma, logger), plugin);
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private ShownModel knows(String name) {
        final ShownModel shown = mock(ShownModel.class);
        when(shown.getAnimations()).thenReturn(animations);
        when(forma.spawn(eq(name), any())).thenReturn(Optional.of(shown));
        return shown;
    }

    private void load() {
        new ModelsLoadedEvent(null).callEvent();
    }

    private Marker add(PlacedModel model) {
        final Marker marker = model.place(at);
        new EntityAddToWorldEvent(marker, at.getWorld()).callEvent();
        return marker;
    }

    @Test
    @DisplayName("look the way they were placed")
    void dressed() {
        final ShownModel sign = knows("sign");
        when(sign.setSkin("sign_red")).thenReturn(true);
        when(animations.play(any())).thenReturn(Optional.of(mock(PlayingAnimation.class)));
        load();
        add(PlacedModel.builder().model("sign").skin("sign_red").size(2.5F).color("808080,post=ffffff").animation("swing").speed(0.5F).build());
        verify(forma).spawn("sign", at);
        verify(sign).setSize(2.5F);
        verify(sign).setSkin("sign_red");
        verify(sign).setColour(Color.fromRGB(0x808080));
        verify(sign).setColour("post", Color.WHITE);
        verify(animations).play(Play.builder().animation("swing").speed(0.5F).loop(Animation.Loop.LOOP).build());
        verify(logger, never()).warn(any(), any(Object[].class));
    }

    @Test
    @DisplayName("are there once for every loaded marker, however often it loads")
    void once() {
        final ShownModel lamp = knows("lamp");
        final Marker marker = add(PlacedModel.builder().model("lamp").build());
        verify(forma, never()).spawn(any(), any());
        load();
        verify(forma).spawn("lamp", at);

        new EntityRemoveFromWorldEvent(marker, at.getWorld()).callEvent();
        verify(lamp).remove();
        new EntityAddToWorldEvent(marker, at.getWorld()).callEvent();
        verify(forma, times(2)).spawn("lamp", at);

        load();
        verify(lamp, times(2)).remove();
        verify(forma, times(3)).spawn("lamp", at);
    }

    @Test
    @DisplayName("follow the aim of whoever is about to place them, and only they see it")
    void aimed() {
        final PlayerMock player = MockBukkit.getMock().addPlayer();
        final AimedModels aimed = new AimedModels(forma, new ModelDrawer(() -> forma, logger));
        final ShownModel lamp = mock(ShownModel.class);
        when(lamp.getAnimations()).thenReturn(animations);
        when(forma.spawn("lamp", at, player)).thenReturn(Optional.of(lamp));
        PlacedModel.builder().model("lamp").build().aim(plugin, player, at);
        aimed.run();
        aimed.run();
        verify(forma, times(1)).spawn("lamp", at, player);
        assertTrue(at.getWorld().getEntitiesByClass(Marker.class).isEmpty());

        final Location next = at.clone().add(2, 0, 0);
        PlacedModel.builder().model("lamp").size(3).build().aim(plugin, player, next);
        aimed.run();
        verify(forma, times(1)).spawn(any(), any(), any());
        verify(lamp).setLocation(next);
        verify(lamp).setSize(3);

        PlacedModel.builder().model("sign").build().aim(plugin, player, next);
        aimed.run();
        verify(lamp).remove();
        verify(forma).spawn("sign", next, player);

        PlacedModel.stopAiming(plugin, player);
        aimed.run();
        verify(forma, times(2)).spawn(any(), any(), any());
    }

    @Test
    @DisplayName("fit in the room there is when someone only looks at them, with their middle where it should be")
    void looked() {
        final PlayerMock player = MockBukkit.getMock().addPlayer();
        final AimedModels aimed = new AimedModels(forma, new ModelDrawer(() -> forma, logger));
        final ShownModel tower = mock(ShownModel.class);
        when(tower.getAnimations()).thenReturn(animations);
        // Eight high from its own origin, and three to one side
        when(tower.getBox()).thenReturn(new BoundingBox(-1, 0, -1, 3, 8, 1).shift(at));
        when(forma.spawn("tower", at, player)).thenReturn(Optional.of(tower));
        final PlacedModel model = PlacedModel.builder().model("tower").build();
        model.preview(plugin, player, at, 2);
        aimed.run();
        verify(tower).setSize(0.25F);
        verify(tower).setLocation(at.clone().subtract(0, 1, 0));
        verify(tower).setLight(new Display.Brightness(15, 15));
        verify(tower, never()).setGlow(any());

        model.preview(plugin, player, at, 4);
        aimed.run();
        verify(tower).setSize(0.5F);
        verify(forma, times(1)).spawn(any(), any(), any());

        // Then it is in their hand
        model.aim(plugin, player, at);
        aimed.run();
        verify(tower).remove();
        verify(forma, times(2)).spawn("tower", at, player);
        verify(tower).setGlow(Color.WHITE);
    }

    @Test
    @DisplayName("move by themselves when they have the animation for it")
    void idle() {
        knows("lamp");
        when(animations.play(any())).thenReturn(Optional.empty());
        load();
        add(PlacedModel.builder().model("lamp").build());
        verify(animations).play(Play.builder().animation("idle").loop(Animation.Loop.LOOP).build());
        verify(logger, never()).warn(any(), any(Object[].class));
    }

    @Test
    @DisplayName("also show without a marker in the world, as long as the world says so")
    void unplaced() {
        final ShownModel lamp = knows("lamp");
        final ModelDrawer drawer = new ModelDrawer(() -> forma, logger);
        MockBukkit.getMock().getPluginManager().registerEvents(drawer, plugin);
        final Marker marker = PlacedModel.builder().model("lamp").build().unplaced(at);
        PlacedModel.show(plugin, at.getWorld(), List.of(marker));
        drawer.run();
        verify(forma, never()).spawn(any(), any());
        load();
        drawer.run();
        drawer.run();
        verify(forma, times(1)).spawn("lamp", at);
        load();
        drawer.run();
        verify(forma, times(2)).spawn("lamp", at);
        verify(lamp, times(1)).remove();

        PlacedModel.show(plugin, at.getWorld(), List.of());
        drawer.run();
        verify(lamp, times(2)).remove();
        assertTrue(at.getWorld().getEntitiesByClass(Marker.class).isEmpty());
    }

    @Test
    @DisplayName("are hidden from who asked, also when they come later, until they leave")
    void hidden() {
        final ModelDrawer drawer = new ModelDrawer(() -> forma, logger);
        MockBukkit.getMock().getPluginManager().registerEvents(drawer, plugin);
        final PlayerMock mira = MockBukkit.getMock().addPlayer();
        final PlayerMock tovan = MockBukkit.getMock().addPlayer();
        final ShownModel lamp = knows("lamp");
        final ShownModel sign = knows("sign");
        load();
        add(PlacedModel.builder().model("lamp").build());
        drawer.setHidden(mira, true);
        verify(lamp).setHidden(mira, true);
        add(PlacedModel.builder().model("sign").build());
        verify(sign).setHidden(mira, true);
        drawer.setHidden(mira, false);
        verify(lamp).setHidden(mira, false);
        verify(sign).setHidden(mira, false);

        drawer.setHidden(mira, true);
        mira.disconnect();
        add(PlacedModel.builder().model("sign").build());
        verify(sign, times(2)).setHidden(mira, true);
        verify(lamp, never()).setHidden(eq(tovan), anyBoolean());
    }

    @Test
    @DisplayName("that nobody has are logged once and left out")
    void missing() {
        final ShownModel lamp = knows("lamp");
        load();
        add(PlacedModel.builder().model("gone").build());
        add(PlacedModel.builder().model("gone").build());
        add(PlacedModel.builder().model("lamp").build());
        verify(logger, times(1)).warn(contains("There is no"), any(Object[].class));
        verify(lamp).setSize(1);
    }
}
