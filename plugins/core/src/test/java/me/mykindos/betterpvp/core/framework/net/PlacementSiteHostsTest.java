package me.mykindos.betterpvp.core.framework.net;

import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Asking the Placement service where a site lives")
class PlacementSiteHostsTest {

    private final RecordingMessageBus bus = new RecordingMessageBus();
    private final PlacementSiteHosts hosts = new PlacementSiteHosts(bus);

    @Test
    @DisplayName("the question names the site, its owner, whether it is owned and who asked")
    void askCarriesTheSite() {
        bus.replies = List.of(BusMessage.of(PlacementMessages.PLACE, Map.of(PlacementMessages.SERVER, "camp-7",
                PlacementMessages.OUTCOME, PlacementMessages.ALLOCATED)));

        final Optional<String> host = hosts.hostFor("camp", 42, true, "Clans-1").join();

        assertEquals(Optional.of("camp-7"), host);
        final BusMessage asked = bus.requested.get(0);
        assertEquals(PlacementMessages.PLACE, asked.getTopic());
        assertEquals(Map.of(PlacementMessages.SITE, "camp", PlacementMessages.OWNER, "42",
                PlacementMessages.OWNED, "true", PlacementMessages.ASKER, "Clans-1"), asked.getPayload());
    }

    @Test
    @DisplayName("silence means nobody decided, so nothing moves")
    void noAnswerIsEmpty() {
        assertTrue(hosts.hostFor("camp", 42, true, "Clans-1").join().isEmpty());
    }

    @Test
    @DisplayName("an answer that names no server is empty too")
    void unavailableIsEmpty() {
        bus.replies = List.of(BusMessage.of(PlacementMessages.PLACE, Map.of(
                PlacementMessages.OUTCOME, PlacementMessages.UNAVAILABLE,
                PlacementMessages.REASON, "no camp server could be allocated")));

        assertTrue(hosts.hostFor("camp", 42, true, "Clans-1").join().isEmpty());
    }

    @Test
    @DisplayName("while a server is starting Placement is asked again, until it is up or takes too long")
    void waitsForAServerThatIsStarting() {
        final List<BusMessage> starting = List.of(BusMessage.of(PlacementMessages.PLACE, Map.of(
                PlacementMessages.OUTCOME, PlacementMessages.UNAVAILABLE, PlacementMessages.STARTING, "true")));
        bus.replies = starting;
        final PlacementSiteHosts patient = new PlacementSiteHosts(bus, Duration.ofMillis(10), Duration.ofSeconds(30));
        final CompletableFuture<Optional<String>> host = patient.awaitHostFor("camp", 42, true, "Clans-1");
        assertFalse(host.isDone());
        assertTrue(patient.hostFor("camp", 42, true, "Clans-1").join().isEmpty(), "a drain can't wait for it");
        bus.replies = List.of();
        bus.replies = List.of(BusMessage.of(PlacementMessages.PLACE, Map.of(PlacementMessages.SERVER, "camp-7",
                PlacementMessages.OUTCOME, PlacementMessages.ALLOCATED)));
        assertEquals(Optional.of("camp-7"), host.join());

        bus.replies = starting;
        final PlacementSiteHosts hasty = new PlacementSiteHosts(bus, Duration.ofMillis(10), Duration.ofMillis(100));
        assertTrue(hasty.awaitHostFor("camp", 42, true, "Clans-1").join().isEmpty());
    }

    @Test
    @DisplayName("asking for a server of a role names the role and who asked")
    void roleAskCarriesTheRole() {
        bus.replies = List.of(BusMessage.of(PlacementMessages.PLACE_ROLE, Map.of(PlacementMessages.SERVER, "resource-2",
                PlacementMessages.OUTCOME, PlacementMessages.PLACED)));

        assertEquals(Optional.of("resource-2"), hosts.hostForRole("resource", "resource-1").join());
        final BusMessage asked = bus.requested.get(0);
        assertEquals(PlacementMessages.PLACE_ROLE, asked.getTopic());
        assertEquals(Map.of(PlacementMessages.ROLE, "resource", PlacementMessages.ASKER, "resource-1"), asked.getPayload());
    }

    @Test
    @DisplayName("getting ready for travellers names the site and asks once")
    void prepareNamesTheSite() {
        hosts.prepare("mining");

        assertEquals(1, bus.requested.size());
        assertEquals(PlacementMessages.PREPARE, bus.requested.get(0).getTopic());
        assertEquals(Map.of(PlacementMessages.SITE, "mining"), bus.requested.get(0).getPayload());
    }

    @Test
    @DisplayName("asking where a player belongs asks as a join does")
    void homeAsksAsAJoin() {
        final UUID player = UUID.randomUUID();
        bus.replies = List.of(BusMessage.of(PlacementMessages.JOIN, Map.of(PlacementMessages.SERVER, "spawn-1",
                PlacementMessages.SITE, "spawn", PlacementMessages.OUTCOME, PlacementMessages.PLACED)));

        assertEquals(Optional.of("spawn-1"), hosts.homeFor(player, "dungeon-1").join());
        assertEquals(Map.of(PlacementMessages.PLAYER, player.toString(), PlacementMessages.ASKER, "dungeon-1"),
                bus.requested.get(0).getPayload());
    }
}
