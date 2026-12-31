package me.mykindos.betterpvp.clans.world.camp.settler;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.behavior.TagBehavior;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Dressing a camp NPC like a settler")
class SettlerModelsTest {

    private static final SettlerLook WANTED = new SettlerLook("smith", "skin_smith", "stand", "walk", "forge", 2.0, List.of());
    private static final SettlerLook DEFAULT = new SettlerLook("villager", null, "idle", "walk", "work", 1.0, List.of());

    private final SettlerConfig config = mock(SettlerConfig.class);
    private final Models models = mock(Models.class);
    private final ModeledNPC npc = mock(ModeledNPC.class);
    private final ShownModel model = mock(ShownModel.class);
    private final SettlerModels settlerModels = new SettlerModels(config, models);

    @BeforeEach
    void setUp() {
        when(config.defaultLook()).thenReturn(DEFAULT);
        when(models.exists("villager")).thenReturn(true);
        when(npc.wear(anyString())).thenReturn(model);
    }

    private void dress() {
        settlerModels.dress(npc, WANTED, Component.text("Ada"), Component.text("Smith"));
        // The name and the role, whether or not there is a model
        verify(npc, times(2)).addBehavior(any(TagBehavior.class));
    }

    @Test
    @DisplayName("shows the look, with a hitbox that doesn't grow with its size")
    void wearsTheLook() {
        when(models.exists("smith")).thenReturn(true);
        when(models.exists("skin_smith")).thenReturn(true);

        dress();

        verify(npc).wear("smith");
        verify(model).setSize(2f);
        verify(model).setHitboxSize(0.75f);
        verify(model).setAct(Act.IDLE, Clips.loop("stand", 0));
        verify(model).setSkin("skin_smith");
    }

    @Test
    @DisplayName("shows the default look while the skin is not installed")
    void fallsBack() {
        when(models.exists("smith")).thenReturn(true);

        dress();

        verify(npc).wear("villager");
        verify(model).setHitboxSize(1.5f);
        verify(model).setAct(Act.IDLE, Clips.loop("idle", 0));
        verify(model, never()).setSkin(anyString());
    }

    @Test
    @DisplayName("leaves the body as it is when no model is installed, and still names it")
    void withoutModels() {
        when(models.exists("villager")).thenReturn(false);

        dress();

        verify(npc, never()).wear(anyString());
    }
}
