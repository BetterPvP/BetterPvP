package me.mykindos.betterpvp.core.loot.chest;

import dev.brauw.golem.api.ModelClickEvent;
import dev.brauw.golem.api.ShownModel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Clicking a loot chest")
class LootChestListenerTest {

    private final LootChestManager chests = mock(LootChestManager.class);
    private final LootChestListener listener = new LootChestListener(chests);
    private final ShownModel chest = mock(ShownModel.class);
    private final ModelClickEvent click = mock(ModelClickEvent.class);

    @Test
    @DisplayName("opens it")
    void opens() {
        when(click.getModel()).thenReturn(chest);

        listener.onClick(click);

        verify(chests).open(chest);
    }

    @Test
    @DisplayName("does nothing when it is a hit")
    void hit() {
        when(click.isHit()).thenReturn(true);
        when(click.getModel()).thenReturn(chest);

        listener.onClick(click);

        verify(chests, never()).open(chest);
    }
}
