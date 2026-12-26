package me.mykindos.betterpvp.core.utilities.model.display.actionbar;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

@DisplayName("The next action bar message")
class ActionBarTest {

    private final Gamer gamer = mock(Gamer.class);
    private final ActionBar actionBar = new ActionBar();

    @Test
    @DisplayName("is shown when it has text the first time it's asked and none after that")
    void messageThatRunsOutWhileItIsPicked() {
        actionBar.add(1, answering((String) null));
        actionBar.add(10, answering("Leap 0.1s", null));

        assertEquals("Leap 0.1s", next());
        assertEquals("", next());
    }

    @Test
    @DisplayName("is one that has text when the first in the queue is empty")
    void skipsAnEmptyMessage() {
        actionBar.add(1, answering((String) null));
        actionBar.add(5, answering((String) null));
        actionBar.add(10, answering("Ready"));

        assertEquals("Ready", next());
    }

    @Test
    @DisplayName("is the one with the lowest priority number when it has text")
    void lowestNumberFirst() {
        actionBar.add(10, answering("second"));
        actionBar.add(1, answering("first"));

        assertEquals("first", next());
    }

    @Test
    @DisplayName("is nothing when every queued message is empty")
    void everyMessageEmpty() {
        actionBar.add(10, answering((String) null));
        actionBar.add(1, answering((String) null));

        assertEquals("", next());
    }

    private String next() {
        return PlainTextComponentSerializer.plainText().serialize(actionBar.nextComponent(gamer));
    }

    /** A message that gives each answer in turn, and nothing once they run out. */
    private static DisplayObject<Component> answering(String... texts) {
        final Iterator<String> answers = Arrays.asList(texts).iterator();
        return new DisplayObject<>(ignored -> {
            final String text = answers.hasNext() ? answers.next() : null;
            return text == null ? null : Component.text(text);
        });
    }
}
