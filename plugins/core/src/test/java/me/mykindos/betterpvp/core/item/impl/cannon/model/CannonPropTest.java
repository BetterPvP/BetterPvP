package me.mykindos.betterpvp.core.item.impl.cannon.model;

import dev.brauw.golem.api.ShownBone;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.item.impl.cannon.firing.CannonFiringMode;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A cannon's model")
class CannonPropTest {

    private final World world = mock(World.class);
    private final Entity body = mock(Entity.class);
    private final Models models = mock(Models.class);
    private final ShownModel model = mock(ShownModel.class);
    private CannonProp cannon;

    @BeforeEach
    void setUp() {
        final SceneObjectFactory factory = mock(SceneObjectFactory.class);
        when(factory.getModels()).thenReturn(models);
        when(models.wear(body, "cannon")).thenReturn(model);
        when(body.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(body.getLocation()).thenAnswer(invocation -> new Location(world, 1, 64, 1));
        final CannonArchetype archetype = CannonArchetype.builder().id("test")
                .fuse(() -> 1).cooldown(() -> 1).firingMode(mock(CannonFiringMode.class)).build();
        final CannonProperties properties = CannonProperties.builder().size(1.6).showHealthBar(false).enabled(false).build();
        cannon = new CannonProp(factory, mock(CannonService.class), UUID.randomUUID(), null, archetype, properties, 20);
        cannon.init(body);
    }

    @Test
    @DisplayName("has the cannon's size, a click box a little larger, and shows from far away but not through walls")
    void dressing() {
        verify(model).setSize(1.6f);
        // Golem multiplies it by the size, so the box is 1.6 + 0.4 times the file's.
        verify(model).setHitboxSize(1.25f);
        verify(model).setDistance(512);
        verify(model, never()).setAlwaysAnimated(anyBoolean());
    }

    @Test
    @DisplayName("fires from its muzzle bone, or from where it stands without one")
    void muzzle() {
        assertEquals(new Location(world, 1, 64, 1), cannon.getMuzzle());

        final ShownBone muzzle = mock(ShownBone.class);
        when(muzzle.getLocation()).thenReturn(Optional.of(new Location(world, 2, 65, 1)));
        when(model.getBone("tnt_start")).thenReturn(Optional.of(muzzle));
        assertEquals(new Location(world, 2, 65, 1), cannon.getMuzzle());
    }
}
