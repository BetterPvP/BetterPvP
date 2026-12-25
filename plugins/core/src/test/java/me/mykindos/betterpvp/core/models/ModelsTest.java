package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.Wearer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Showing Golem's models")
class ModelsTest {

    private final Forma forma = mock(Forma.class);
    private final Wearer wearer = mock(Wearer.class);
    private final Entity entity = mock(Entity.class);
    private final Location place = new Location(mock(World.class), 1, 2, 3);
    private final Models models = new Models(() -> forma);

    @BeforeEach
    void setUp() {
        when(forma.spawn(any(), any())).thenReturn(Optional.empty());
        when(forma.wearer(entity)).thenReturn(wearer);
        when(wearer.add(any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("a model stands at a place or goes on an entity")
    void shows() {
        final ShownModel placed = mock(ShownModel.class);
        final ShownModel worn = mock(ShownModel.class);
        when(forma.spawn("crate", place)).thenReturn(Optional.of(placed));
        when(wearer.add("hat")).thenReturn(Optional.of(worn));

        assertSame(placed, models.place("crate", place));
        assertSame(worn, models.wear(entity, "hat"));
    }

    @Test
    @DisplayName("a model that isn't loaded is an error that names it")
    void missing() {
        assertEquals("Golem has no model named crate",
                assertThrows(IllegalStateException.class, () -> models.place("crate", place)).getMessage());
        assertEquals("Golem has no model named hat",
                assertThrows(IllegalStateException.class, () -> models.wear(entity, "hat")).getMessage());
    }
}
