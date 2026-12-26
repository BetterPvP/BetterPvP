package me.mykindos.betterpvp.core.scene.indicator;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Animation;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.SceneObject;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("An indicator drawn as a model")
class ModelIndicatorStyleTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("loops its clip on an entity of its own, leaves clicks to what is behind it, and goes with that entity")
    void create() {
        final Models models = mock(Models.class);
        final ShownModel model = mock(ShownModel.class);
        when(models.wear(any(), eq("arrow"))).thenReturn(model);

        final SceneObject indicator = new ModelIndicatorStyle(models, "arrow", "bounce", 1.5)
                .create(new Location(server.addSimpleWorld("world"), 0, 70, 0));

        final Entity body = indicator.getEntity();
        verify(models).wear(body, "arrow");
        verify(model).setSize(1.5f);
        verify(model).setAct(Act.IDLE, Play.builder().animation("bounce").loop(Animation.Loop.LOOP).build());
        verify(model).setClickable(false);
        verify(model).setHitboxUsed(false);

        indicator.remove();
        assertFalse(body.isValid());
    }
}
