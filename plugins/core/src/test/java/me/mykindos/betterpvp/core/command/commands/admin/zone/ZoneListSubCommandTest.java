package me.mykindos.betterpvp.core.command.commands.admin.zone;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@code /zone list}: zones grouped by namespace, a large namespace folded unless asked for, and a namespace filter.
 */
class ZoneListSubCommandTest {

    private ServerMock server;
    private PlayerMock admin;
    private final List<Zone> zones = new ArrayList<>();
    private ZoneListSubCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        admin = server.addPlayer("Admin");
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getAllZones()).thenReturn(zones);
        command = new ZoneListSubCommand(manager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("With no zones it says so")
    void noZones() {
        run();

        assertEquals(List.of("Zones> No zones are registered."), lines());
    }

    @Test
    @DisplayName("Zones are grouped by namespace and listed by key, discoverable ones marked and tags shown")
    void grouped() {
        zone("spawn:market", "Market", true, Set.of("safe"));
        zone("spawn:docks", "Docks", false, Set.of());
        zone("clans:wolves", "Wolves", false, Set.of());

        run();

        assertEquals(List.of(
                "Zones> 3 zones across 2 namespace(s)",
                "Zones> clans (1)",
                "Zones>   wolves Wolves",
                "Zones> spawn (2)",
                "Zones>   docks Docks",
                "Zones>   ✦ market Market [safe]"), lines());
    }

    @Test
    @DisplayName("A namespace with more than ten zones is folded, and listing that namespace expands it")
    void largeNamespacesFold() {
        IntStream.range(0, 11).forEach(i -> zone("dungeon:room" + i, "Room " + i, false, Set.of()));

        run();
        assertEquals(List.of("Zones> 11 zones across 1 namespace(s)",
                "Zones> dungeon — 11 zones (/zone list dungeon to expand)"), lines());

        run("dungeon");
        final List<String> expanded = lines();
        assertEquals("Zones> 11 zones across 1 namespace(s) (filtered: dungeon)", expanded.getFirst());
        assertEquals(13, expanded.size());
    }

    @Test
    @DisplayName("An unknown namespace is reported, and the first argument completes namespaces")
    void filtersAndCompletion() {
        zone("spawn:market", "Market", false, Set.of());
        zone("clans:wolves", "Wolves", false, Set.of());

        run("nowhere");
        assertEquals(List.of("Zones> No zones in namespace nowhere."), lines());
        assertEquals(List.of("spawn"), command.processTabComplete(admin, new String[]{"sp"}));
        assertTrue(command.processTabComplete(admin, new String[]{}).isEmpty());
        assertEquals("NONE", command.getArgumentType(2));
    }

    private void zone(String key, String name, boolean discoverable, Set<String> tags) {
        final Zone zone = mock(Zone.class);
        when(zone.getKey()).thenReturn(Key.key(key));
        when(zone.getDisplayName()).thenReturn(Component.text(name));
        when(zone.isDiscoverable()).thenReturn(discoverable);
        when(zone.getTags()).thenReturn(tags);
        zones.add(zone);
    }

    private void run(String... args) {
        final String id = admin.getUniqueId().toString();
        command.execute(admin, new Client(1, new Gamer(1, id), id, "Admin", Rank.ADMIN), args);
    }

    private List<String> lines() {
        final List<String> lines = new ArrayList<>();
        Component message;
        while ((message = admin.nextComponentMessage()) != null) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(message));
        }
        return lines;
    }
}
