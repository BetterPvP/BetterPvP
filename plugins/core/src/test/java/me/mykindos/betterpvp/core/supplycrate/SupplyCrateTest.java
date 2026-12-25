package me.mykindos.betterpvp.core.supplycrate;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.Animations;
import dev.brauw.golem.api.ModelClickEvent;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.models.Models;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A supply crate")
class SupplyCrateTest {

    private final Models models = mock(Models.class);
    private final ShownModel falling = model();
    private final ShownModel landed = model();
    private final SupplyCrateController controller = new SupplyCrateController(models);
    private final SupplyCrateListener listener = new SupplyCrateListener(controller, mock(Core.class));
    private Player player;
    private Location sky;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        player = server.addPlayer();
        sky = new Location(server.addSimpleWorld("world"), 0, 200, 0, 90, 0);
        when(models.place(eq("parachute"), any())).thenReturn(falling);
        when(models.place(eq("supply_crate"), any())).thenReturn(landed);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("falls with the model of its type, at its size, and can't be clicked on the way")
    void falls() {
        controller.spawnSupplyCrate(new Type(), sky, player);

        verify(falling).setSize(2);
        verify(falling).setDistance(512);
        verify(falling.getAnimations()).play(Act.IDLE.getPlay());
        verify(falling, never()).setClickable(anyBoolean());
    }

    @Test
    @DisplayName("becomes a crate where it lands, facing the same way, and each click takes out one piece of loot")
    void lands() {
        final SupplyCrate crate = controller.spawnSupplyCrate(new Type(), sky, player);
        click(falling, false);
        assertFalse(crate.hasLoot());

        crate.tick();
        crate.impact();
        crate.tick();

        final ArgumentCaptor<Location> places = ArgumentCaptor.forClass(Location.class);
        verify(models).place(eq("parachute"), places.capture());
        verify(falling).setLocation(places.capture());
        verify(models).place(eq("supply_crate"), places.capture());
        verify(landed).setLocation(places.capture());
        assertEquals(List.of(0f, 0f, 0f, 0f), places.getAllValues().stream().map(Location::getYaw).toList());

        verify(falling).remove();
        verify(landed).setSize(2);
        verify(landed).setClickable(true);
        assertTrue(crate.hasLoot());

        click(landed, true);
        click(model(), false);
        assertTrue(crate.hasLoot());

        click(landed, false);
        assertFalse(crate.hasLoot());
    }

    private void click(ShownModel model, boolean hit) {
        listener.onRightClick(new ModelClickEvent(player, model, null, hit));
    }

    private static ShownModel model() {
        final ShownModel model = mock(ShownModel.class);
        final Animations animations = mock(Animations.class);
        when(model.getAnimations()).thenReturn(animations);
        return model;
    }

    private static final class Type implements SupplyCrateType {

        @Override
        public double getSize() {
            return 2;
        }

        @Override
        public String getDisplayName() {
            return "Test Crate";
        }

        @Override
        public String getModelId() {
            return "parachute";
        }

        @Override
        public LootTable getLootTable() {
            final Loot<?, ?> loot = mock(Loot.class);
            when(loot.getCondition()).thenReturn(context -> true);
            return LootTable.builder().id("test").guaranteedLoot(List.of(loot)).build();
        }
    }
}
