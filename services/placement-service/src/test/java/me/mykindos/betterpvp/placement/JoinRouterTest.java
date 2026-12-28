package me.mykindos.betterpvp.placement;

import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.junit.jupiter.api.Test;

import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A joining player goes to their clan's camp, to Spawn without one, and is turned away while their clan is unknown. */
class JoinRouterTest {

    private final Placer placer = mock(Placer.class);
    private final Memberships memberships = mock(Memberships.class);
    private final Arrivals arrivals = mock(Arrivals.class);
    private final JoinRouter router = new JoinRouter(placer, memberships, arrivals, "camp", "spawn");
    private final UUID player = UUID.randomUUID();

    JoinRouterTest() {
        when(placer.place("spawn", 0, false)).thenReturn(PlacementDecision.of(PlacementMessages.PLACED, "spawn-1"));
    }

    @Test
    void aClanMemberGoesToTheirCampAndIsExpectedThere() throws Exception {
        when(memberships.clanOf(player)).thenReturn(OptionalLong.of(7));
        when(placer.place("camp", 7, true)).thenReturn(PlacementDecision.of(PlacementMessages.HOSTED, "camp-a"));

        final JoinDecision joined = router.join(player);

        assertEquals("camp", joined.getSite());
        assertEquals("camp-a", joined.getPlacement().getServer());
        verify(arrivals).expect(player, "camp", 7, "camp-a");
    }

    @Test
    void aPlayerWithoutAClanGoesToSpawn() throws Exception {
        when(memberships.clanOf(player)).thenReturn(OptionalLong.empty());

        final JoinDecision joined = router.join(player);

        assertEquals("spawn", joined.getSite());
        assertEquals("spawn-1", joined.getPlacement().getServer());
        verify(arrivals).expect(player, "spawn", 0, "spawn-1");
    }

    @Test
    void aCampThatIsStartingIsWaitedFor() throws Exception {
        when(memberships.clanOf(player)).thenReturn(OptionalLong.of(7));
        when(placer.place("camp", 7, true)).thenReturn(PlacementDecision.starting("camp"));

        final JoinDecision joined = router.join(player);

        assertEquals("camp", joined.getSite());
        assertTrue(joined.getPlacement().isStarting());
    }

    @Test
    void aCampThatCannotBePlacedSendsThePlayerToSpawn() throws Exception {
        when(memberships.clanOf(player)).thenReturn(OptionalLong.of(7));
        when(placer.place("camp", 7, true)).thenReturn(PlacementDecision.unavailable("no camp server"));

        assertEquals("spawn", router.join(player).getSite());
    }

    @Test
    void oneLostMembershipAnswerIsAskedAgain() throws Exception {
        when(memberships.clanOf(player)).thenThrow(new MembershipUnknownException("lost")).thenReturn(OptionalLong.of(7));
        when(placer.place("camp", 7, true)).thenReturn(PlacementDecision.of(PlacementMessages.HOSTED, "camp-a"));

        assertEquals("camp-a", router.join(player).getPlacement().getServer());
    }

    @Test
    void aPlayerWhoseClanStaysUnknownIsTurnedAwayAndExpectedNowhere() throws Exception {
        when(memberships.clanOf(player)).thenThrow(new MembershipUnknownException("lost"));

        final JoinDecision joined = router.join(player);

        assertEquals(PlacementMessages.UNAVAILABLE, joined.getPlacement().getOutcome());
        assertEquals("the player's clan could not be found out", joined.getPlacement().getReason());
        verify(placer, never()).place(anyString(), anyLong(), any(Boolean.class));
        verify(arrivals, never()).expect(any(), anyString(), anyLong(), anyString());
    }

}
