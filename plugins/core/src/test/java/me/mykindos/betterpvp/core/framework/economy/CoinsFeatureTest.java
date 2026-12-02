package me.mykindos.betterpvp.core.framework.economy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class CoinsFeatureTest {

    @Test
    void registersTheListenersThatDropAndPickUpCoins() {
        final CoinDeathListener drops = mock(CoinDeathListener.class);
        final CoinPickupListener pickups = mock(CoinPickupListener.class);

        assertEquals(List.of(drops, pickups), List.copyOf(new CoinsFeature(drops, pickups).listeners()));
    }

}
