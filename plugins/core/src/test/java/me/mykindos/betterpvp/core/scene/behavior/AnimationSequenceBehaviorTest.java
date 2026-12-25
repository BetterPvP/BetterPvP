package me.mykindos.betterpvp.core.scene.behavior;

import dev.brauw.golem.api.Animations;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.Wearer;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.HasModels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A sequence of clips on a scene entity's models")
class AnimationSequenceBehaviorTest {

    private final HasModels owner = mock(HasModels.class);
    private final Wearer wearer = mock(Wearer.class);
    private final Animations animations = mock(Animations.class);

    @BeforeEach
    void setUp() {
        final ShownModel model = mock(ShownModel.class);
        when(model.getAnimations()).thenReturn(animations);
        when(wearer.getModels()).thenReturn(List.of(model));
        when(owner.getWearer()).thenReturn(wearer);
    }

    private static void tick(AnimationSequenceBehavior sequence, int times) {
        for (int i = 0; i < times; i++) {
            sequence.tick();
        }
    }

    @Test
    @DisplayName("plays each clip in turn and starts over after the last")
    void goesRound() {
        tick(new AnimationSequenceBehavior(owner, List.of("wave", "nod"), 0), 3);

        final var order = inOrder(animations);
        order.verify(animations).play(Clips.of("wave", 0, 0, 1, true));
        order.verify(animations).play(Clips.of("nod", 0, 0, 1, true));
        order.verify(animations).play(Clips.of("wave", 0, 0, 1, true));
    }

    @Test
    @DisplayName("waits for its interval between two clips")
    void waits() {
        tick(new AnimationSequenceBehavior(owner, List.of("wave", "nod"), 60_000), 5);

        verify(animations, times(1)).play(any());
    }

    @Test
    @DisplayName("plays nothing while the entity has no body, and needs at least one clip")
    void withoutABody() {
        when(owner.getWearer()).thenReturn(null);
        tick(new AnimationSequenceBehavior(owner, List.of("wave"), 0), 2);

        verify(animations, never()).play(any());
        assertThrows(IllegalArgumentException.class, () -> new AnimationSequenceBehavior(owner, List.of(), 0));
    }
}
