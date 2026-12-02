package me.mykindos.betterpvp.core.framework.economy;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

/** The drop is the configured share plus any bonus share of the balance, plus any flat bonus. */
class CoinDropEventTest {

    private final Player player = mock(Player.class);

    @Test
    void withoutBonusesTheDropIsTheConfiguredShare() {
        final CoinDropEvent event = new CoinDropEvent(player, 1_000);

        assertEquals(100, event.getTotalDropAmount(0.10));
        assertSame(player, event.getPlayer());
        assertEquals(1_000, event.getTotalBalance());
    }

    @Test
    void bonusesAddToTheShareAndThenTheFlatAmount() {
        final CoinDropEvent event = new CoinDropEvent(player, 1_000);
        event.setPercentageBonus(0.05);
        event.setFlatAmountBonus(20);

        assertEquals(170, event.getTotalDropAmount(0.10));
    }

    @Test
    void aFractionOfACoinIsDropped() {
        assertEquals(3, new CoinDropEvent(player, 39).getTotalDropAmount(0.10));
    }

    @Test
    void everyDropEventSharesOneHandlerList() {
        assertSame(CoinDropEvent.getHandlerList(), new CoinDropEvent(player, 0).getHandlers());
    }

}
