package me.mykindos.betterpvp.core.scene.behavior;

import dev.brauw.golem.api.AnimationScriptEvent;
import dev.brauw.golem.api.PlayingAnimation;
import dev.brauw.golem.api.ShownModel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

@DisplayName("Script keyframes reach the handlers of the model that played them")
class ModelScriptDispatcherTest {

    private final ModelScriptDispatcher dispatcher = new ModelScriptDispatcher();
    private final ShownModel model = mock(ShownModel.class);
    private final PlayingAnimation playing = mock(PlayingAnimation.class);
    private final List<String> heard = new ArrayList<>();

    private ModelScriptBehavior listening(ShownModel to, String name) {
        return new ModelScriptBehavior(to, dispatcher) {
            @Override
            public boolean acceptsScript(PlayingAnimation playing, String script) {
                return !script.equals("refused");
            }

            @Override
            public void onScript(PlayingAnimation playing, String script) {
                heard.add(name + " " + script);
                stop();
            }
        };
    }

    private void reach(String script) {
        dispatcher.onScript(new AnimationScriptEvent(model, playing, script));
    }

    @Test
    @DisplayName("without the prefix, and only those the handler accepts")
    void onlyOwnScripts() {
        listening(model, "first").start();
        listening(mock(ShownModel.class), "other").start();

        reach("mm:skill");
        reach("betterpvp:refused");
        reach("betterpvp:strike");

        assertEquals(List.of("first strike"), heard);
    }

    @Test
    @DisplayName("until the handler stops, which it may do while it handles one")
    void untilStopped() {
        listening(model, "a").start();
        listening(model, "b").start();

        reach("betterpvp:strike");
        reach("betterpvp:strike");

        assertEquals(List.of("a strike", "b strike"), heard.stream().sorted().toList());
    }
}
