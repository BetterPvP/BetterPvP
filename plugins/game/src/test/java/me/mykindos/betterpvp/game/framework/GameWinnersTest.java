package me.mykindos.betterpvp.game.framework;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import me.mykindos.betterpvp.game.impl.domination.DominationMatch;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GameWinnersTest {

    @Test
    void aMatchNobodyScoresInHasNoWinnersFromTheMatchBefore() {
        final DominationMatch.Factory matches = mock(DominationMatch.Factory.class);
        final Domination domination = new Domination(matches, () -> mock(PlayerListManager.class), mock(ClientManager.class));
        when(matches.create(domination)).thenReturn(mock(DominationMatch.class));
        final var red = domination.getParticipants().iterator().next();
        // Matches start and end through the package-private hooks GameRegistry calls
        final AbstractGame<?, ?> game = domination;

        game.startMatch();
        domination.setWinners(List.of(red));
        assertEquals(List.of(red), domination.getWinners());
        game.endMatch();

        // The second match's timer runs out with no points scored, so nothing sets a winner
        game.startMatch();

        assertTrue(domination.getWinners().isEmpty());
    }
}
