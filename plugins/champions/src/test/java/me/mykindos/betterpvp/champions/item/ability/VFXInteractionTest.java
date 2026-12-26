package me.mykindos.betterpvp.champions.item.ability;

import dev.brauw.golem.api.Animations;
import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A weapon's visual effect")
class VFXInteractionTest {

    @Test
    @DisplayName("stands at its place at full light, plays its clip, and goes after its time")
    void showsForAMoment() {
        final Models models = mock(Models.class);
        final Champions champions = mock(Champions.class);
        final ShownModel model = mock(ShownModel.class);
        final Animations animations = mock(Animations.class);
        final Location ahead = new Location(null, 1, 64, 3, 90, 0);
        when(model.getAnimations()).thenReturn(animations);
        when(models.place("slash", ahead)).thenReturn(model);
        final VFXInteraction effect = new VFXInteraction(champions, models, "slash", 15);
        effect.setLocationMutator((actor, context) -> ahead);
        effect.setModelConsumer(shown -> shown.getAnimations().play(Clips.of("slash_1", 0, 0, 1, true)));

        try (MockedStatic<UtilServer> server = mockStatic(UtilServer.class)) {
            assertTrue(effect.doExecute(mock(InteractionActor.class), new InteractionContext(), null, null).isSuccess());

            verify(model).setLight(new Display.Brightness(15, 15));
            verify(animations).play(Clips.of("slash_1", 0, 0, 1, true));
            verify(model, never()).remove();
            final ArgumentCaptor<Runnable> later = ArgumentCaptor.forClass(Runnable.class);
            server.verify(() -> UtilServer.runTaskLater(eq(champions), later.capture(), eq(15L)));
            later.getValue().run();
            verify(model).remove();
        }
    }
}
