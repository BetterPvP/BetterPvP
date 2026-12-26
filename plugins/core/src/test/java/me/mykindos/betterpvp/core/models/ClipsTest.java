package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.Play;
import dev.brauw.golem.format.Animation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("Clips as configs and markers write them")
class ClipsTest {

    @Test
    @DisplayName("a bare name is a clip of the model itself, played as its file says")
    void ownClip() {
        final Play play = Clips.of("wave", 0.2, 0.1, 1.5, true);

        assertEquals(Play.builder().animation("wave").blendIn(0.2f).blendOut(0.1f).speed(1.5f).force(true).build(), play);
        assertNull(play.getModel());
    }

    @Test
    @DisplayName("model:clip is a clip of another model")
    void borrowedClip() {
        final Play play = Clips.loop("blacksmith:hammer", 0.2);

        assertEquals("blacksmith", play.getModel());
        assertEquals("hammer", play.getAnimation());
        assertEquals(Animation.Loop.LOOP, play.getLoop());
        assertEquals("hammer", Clips.name("blacksmith:hammer"));
    }
}
