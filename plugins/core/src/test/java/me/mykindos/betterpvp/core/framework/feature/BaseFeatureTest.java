package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.tips.Tip;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class BaseFeatureTest {

    private final Listener first = mock(Listener.class);
    private final Listener second = mock(Listener.class);
    private final Command command = mock(Command.class);
    private final Object ticker = new Object();
    private final Reloadable reloadable = mock(Reloadable.class);
    private final Tip tip = mock(Tip.class);

    @Test
    void whatTheConstructorHandsOverIsWhatTheFeatureRegisters() {
        final Feature feature = new Sample();

        assertEquals(List.of(first, second), List.copyOf(feature.listeners()));
        assertEquals(List.of(command), List.copyOf(feature.commands()));
        assertEquals(List.of(ticker), List.copyOf(feature.tickers()));
        assertEquals(List.of(reloadable), List.copyOf(feature.reloadables()));
        assertEquals(List.of(tip), List.copyOf(feature.content().getTips()));
    }

    @Test
    void aFeatureThatHandsOverNothingRegistersNothing() {
        final Feature feature = new BaseFeature() {
        };

        assertEquals(List.of(), List.copyOf(feature.listeners()));
        assertEquals(List.of(), List.copyOf(feature.content().getItems()));
    }

    @Test
    void onlyTheObjectsWithSettingsOfTheirOwnAreReloaded() {
        final Feature feature = new BaseFeature() {
            {
                reloadAny(List.of(ticker, reloadable));
            }
        };

        assertEquals(List.of(reloadable), List.copyOf(feature.reloadables()));
    }

    @Test
    void whatItRegistersCannotBeChangedFromOutside() {
        final Feature feature = new Sample();

        assertThrows(UnsupportedOperationException.class, () -> feature.listeners().clear());
    }

    private final class Sample extends BaseFeature {

        Sample() {
            listen(first);
            listen(Set.of(second));
            command(command);
            tick(ticker);
            reload(List.of(reloadable));
            provide().tips(tip);
        }
    }
}
