package me.mykindos.betterpvp.core.world.site.crew;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CrewServiceTest {

    private static final String BERTH = "north_berth";
    private static final String WORLD = "Season-2/Spawn";
    private static final int CAPACITY = 3;
    private static final String VELORAN = "veloran";

    private CrewService service;
    private UUID alice;
    private UUID bob;
    private UUID carol;
    private UUID dave;

    @BeforeEach
    void setUp() {
        service = new CrewService();
        alice = UUID.randomUUID();
        bob = UUID.randomUUID();
        carol = UUID.randomUUID();
        dave = UUID.randomUUID();
    }

    private Crew musterAlice() {
        return service.muster(alice, BERTH, WORLD, CAPACITY, VELORAN);
    }

    @Nested
    @DisplayName("mustering")
    class Mustering {

        @Test
        @DisplayName("a new captain's crew contains only them")
        void newCrewHoldsOnlyTheCaptain() {
            final Crew crew = musterAlice();

            assertEquals(alice, crew.getCaptain());
            assertEquals(1, crew.size());
            assertTrue(crew.has(alice));
            assertTrue(service.isCaptain(alice));
        }

        @Test
        @DisplayName("a captain who picks a place again starts over, without the crew of the first")
        void musteringAgainStartsOver() {
            final Crew first = musterAlice();
            service.join(bob, first);

            final Crew second = service.muster(alice, BERTH, WORLD, CAPACITY, "camp");

            assertEquals("camp", second.getDestination());
            assertEquals(List.of(alice), List.copyOf(second.roster()));
            assertTrue(service.crewOf(bob).isEmpty());
            assertEquals(List.of(second), service.mustering(WORLD));
        }

        /**
         * Boarding as a captain while crewed under somebody else has to resolve one way or the other; leaving the old
         * crew is the only option that does not put a player in two crews at once.
         */
        @Test
        @DisplayName("a member who boards as a captain leaves the crew they were in")
        void becomingCaptainLeavesTheOldCrew() {
            final Crew alices = musterAlice();
            service.join(bob, alices);

            service.muster(bob, BERTH, WORLD, CAPACITY, VELORAN);

            assertFalse(alices.has(bob));
            assertEquals(1, alices.size());
            assertTrue(service.isCaptain(bob));
        }

        @Test
        @DisplayName("the crews forming in a world are listed, and sailing ones or those elsewhere are not")
        void musteringListsTheCrewsOfOneWorld() {
            final Crew alices = musterAlice();
            final Crew carols = service.muster(carol, BERTH, WORLD, CAPACITY, VELORAN);
            final Crew daves = service.muster(dave, "south_berth", WORLD, CAPACITY, VELORAN);
            service.muster(bob, BERTH, "islands/mining/a1b2c3d4", CAPACITY, VELORAN);
            assertEquals(List.of(alices, carols, daves), service.mustering(WORLD));

            service.depart(alices);
            assertEquals(List.of(carols, daves), service.mustering(WORLD));
        }
    }

    @Nested
    @DisplayName("joining")
    class Joining {

        @Test
        @DisplayName("somebody who joins is aboard at once, and out of the crew they were in")
        void joiningMovesThemOver() {
            final Crew alices = musterAlice();
            final Crew carols = service.muster(carol, BERTH, WORLD, CAPACITY, VELORAN);
            service.join(bob, alices);

            assertTrue(service.join(bob, carols));
            assertTrue(carols.has(bob));
            assertFalse(alices.has(bob));
        }

        @Test
        @DisplayName("a captain who joins another crew gives up their own")
        void aCaptainGivesUpTheirCrew() {
            final Crew alices = musterAlice();
            service.join(bob, alices);
            final Crew carols = service.muster(carol, BERTH, WORLD, CAPACITY, VELORAN);

            assertTrue(service.join(alice, carols));
            assertFalse(service.isCaptain(alice));
            assertTrue(service.crewOf(bob).isEmpty());
            assertEquals(List.of(carols), service.mustering(WORLD));
        }

        @Test
        @DisplayName("somebody already aboard is not added twice")
        void existingMemberIsRejected() {
            final Crew crew = musterAlice();
            service.join(bob, crew);

            assertFalse(service.join(bob, crew));
            assertEquals(2, crew.size());
        }

        @Test
        @DisplayName("a full hull takes nobody, the captain counted, and leaves them in the crew they had")
        void capacityIsEnforced() {
            final Crew crew = musterAlice();
            service.join(bob, crew);
            service.join(carol, crew);
            final Crew daves = service.muster(dave, BERTH, WORLD, 1, VELORAN);

            assertTrue(crew.isFull());
            assertTrue(daves.isFull());
            assertFalse(service.join(dave, crew));
            assertTrue(service.isCaptain(dave));
        }

        @Test
        @DisplayName("a departed crew takes nobody else aboard")
        void sailingCrewIsClosed() {
            final Crew crew = musterAlice();
            service.depart(crew);

            assertFalse(service.join(bob, crew));
        }

        @Test
        @DisplayName("removing a member puts them off the ship but leaves the crew standing")
        void removeMember() {
            final Crew crew = musterAlice();
            service.join(bob, crew);

            assertTrue(service.removeMember(crew, bob));
            assertFalse(crew.has(bob));
            assertTrue(service.isCaptain(alice));
            assertTrue(service.crewOf(bob).isEmpty());
        }

        @Test
        @DisplayName("the captain cannot be removed as if they were a member")
        void captainCannotBeRemoved() {
            final Crew crew = musterAlice();
            assertFalse(service.removeMember(crew, alice));
            assertTrue(crew.has(alice));
        }
    }

    @Nested
    @DisplayName("leaving")
    class Leaving {

        @Test
        @DisplayName("a member leaving only removes themselves")
        void memberLeaves() {
            final Crew crew = musterAlice();
            service.join(bob, crew);
            service.join(carol, crew);

            service.leave(bob);

            assertFalse(crew.has(bob));
            assertTrue(crew.has(carol));
            assertEquals(2, crew.size());
        }

        @Test
        @DisplayName("the captain leaving disbands the crew and releases everyone")
        void captainLeavingDisbands() {
            final Crew crew = musterAlice();
            service.join(bob, crew);

            service.leave(alice);

            assertFalse(service.isCaptain(alice));
            assertTrue(service.crewOf(alice).isEmpty());
            assertTrue(service.crewOf(bob).isEmpty(), "the crew went with the ship they signed onto");
        }

        @Test
        @DisplayName("leaving when not in a crew is harmless")
        void leavingWithoutCrewIsSafe() {
            assertTrue(service.leave(dave).isEmpty());
        }
    }

    @Nested
    @DisplayName("departure")
    class Departure {

        @Test
        @DisplayName("departing freezes the roster")
        void departFreezes() {
            final Crew crew = musterAlice();
            service.join(bob, crew);

            service.depart(crew);

            assertTrue(crew.isSailing());
            assertEquals(2, crew.size());
        }

        /**
         * At sea the destination is already committed and there is nowhere to go, so the dock's rules stop applying —
         * a captain who quits mid-voyage must not strand everyone who sailed with them.
         */
        @Test
        @DisplayName("the roster still resolves after departure")
        void rosterSurvivesDeparture() {
            final Crew crew = musterAlice();
            service.join(bob, crew);
            service.depart(crew);

            assertSame(crew, service.crewOf(bob).orElseThrow());
            assertSame(crew, service.crewOf(alice).orElseThrow());
        }

        @Test
        @DisplayName("the roster lists the captain first so the menu order is stable")
        void rosterPutsCaptainFirst() {
            final Crew crew = musterAlice();
            service.join(bob, crew);
            service.join(carol, crew);

            assertEquals(List.of(alice, bob, carol), List.copyOf(crew.roster()));
        }
    }
}
