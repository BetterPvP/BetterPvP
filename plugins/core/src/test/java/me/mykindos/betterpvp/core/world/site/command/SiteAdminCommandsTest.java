package me.mykindos.betterpvp.core.world.site.command;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import me.mykindos.betterpvp.core.world.site.TeleportingPlayer;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The site admin commands")
class SiteAdminCommandsTest {

    private final SiteInstances instances = mock(SiteInstances.class);
    private ServerMock server;
    private WorldMock spawn;
    private WorldMock campWorld;
    private PlayerMock admin;
    private SiteInstance camp;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        spawn = server.addSimpleWorld("spawn");
        campWorld = server.addSimpleWorld("sites/camp_1");
        campWorld.setSpawnLocation(12, 70, -4);
        admin = TeleportingPlayer.join(server, "Admin");
        admin.teleport(new Location(spawn, 0, 64, 0));
        camp = new SiteInstance(UUID.fromString("a1b2c3d4-0000-0000-0000-000000000001"), SiteKey.of("camp", 1L),
                campWorld.getName(), SiteInstance.State.READY);
        when(instances.matchIdPrefix(any())).thenReturn(List.of());
        when(instances.matchIdPrefix("a1b2")).thenReturn(List.of(camp));
        when(instances.all()).thenReturn(List.of(camp, instance("b2c3d4e5", "sites/camp_2")));
        when(instances.release(any(), anyBoolean())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Nested
    @DisplayName("deleting an instance")
    class Delete {

        private final SiteDeleteSubCommand command = new SiteDeleteSubCommand(instances);

        @Test
        @DisplayName("an empty instance is released")
        void releasesAnEmptyInstance() {
            command.execute(admin, mock(Client.class), "a1b2");

            verify(instances).release(camp.getId(), false);
            assertTrue(messages().getLast().contains("Released a1b2c3d4"));
        }

        @Test
        @DisplayName("an occupied instance needs 'force', which releases it anyway")
        void occupiedNeedsForce() {
            camp.addOccupant(UUID.randomUUID());

            command.execute(admin, mock(Client.class), "a1b2");
            verify(instances, never()).release(any(), anyBoolean());
            assertTrue(messages().getLast().contains("1 occupant(s)"));

            command.execute(admin, mock(Client.class), "a1b2", "FORCE");
            verify(instances).release(camp.getId(), true);
        }

        @Test
        @DisplayName("no id, an unknown id or an ambiguous one releases nothing")
        void badIds() {
            final SiteInstance twin = instance("a1b2ffff", "sites/camp_3");
            when(instances.matchIdPrefix("a1")).thenReturn(List.of(camp, twin));

            command.execute(admin, mock(Client.class));
            command.execute(admin, mock(Client.class), "zzzz");
            command.execute(admin, mock(Client.class), "a1");

            verify(instances, never()).release(any(), anyBoolean());
            final List<String> said = messages();
            assertTrue(said.get(0).contains("Usage: /site delete"));
            assertTrue(said.get(1).contains("No instance matching zzzz"));
            assertTrue(said.get(2).contains("Ambiguous, matches: a1b2c3d4, a1b2ffff"));
        }

        @Test
        @DisplayName("ids complete from the live instances, ignoring case")
        void tabCompletes() {
            assertEquals(List.of("a1b2c3d4"), command.processTabComplete(admin, new String[]{"A1"}));
            assertEquals(List.of("a1b2c3d4", "b2c3d4e5"), command.processTabComplete(admin, new String[]{""}));
            assertTrue(command.processTabComplete(admin, new String[]{"a1", "x"}).isEmpty());
        }
    }

    @Nested
    @DisplayName("teleporting to an instance")
    class Teleport {

        private final SiteTpSubCommand command = new SiteTpSubCommand(instances);

        @Test
        @DisplayName("takes the admin to the instance world's spawn")
        void teleports() {
            command.execute(admin, mock(Client.class), "a1b2");

            assertEquals(campWorld, admin.getWorld());
            assertEquals(12, admin.getLocation().getBlockX());
            assertEquals(-4, admin.getLocation().getBlockZ());
            assertTrue(messages().getLast().contains("Teleported to a1b2c3d4"));
        }

        @Test
        @DisplayName("an instance whose world isn't loaded, an unknown id or no id goes nowhere")
        void staysPut() {
            when(instances.matchIdPrefix("b2c3")).thenReturn(List.of(instance("b2c3d4e5", "sites/unloaded")));

            command.execute(admin, mock(Client.class), "b2c3");
            command.execute(admin, mock(Client.class), "zzzz");
            command.execute(admin, mock(Client.class));

            assertEquals(spawn, admin.getWorld());
            final List<String> said = messages();
            assertTrue(said.get(0).contains("world is not loaded"));
            assertTrue(said.get(2).contains("Usage: /site tp"));
        }

        @Test
        @DisplayName("ids complete from the live instances")
        void tabCompletes() {
            assertEquals(List.of("b2c3d4e5"), command.processTabComplete(admin, new String[]{"b"}));
            assertTrue(command.processTabComplete(admin, new String[]{}).isEmpty());
        }
    }

    @Nested
    @DisplayName("listing sites")
    class Listing {

        private final SiteRegistry registry = mock(SiteRegistry.class);
        private final SiteListSubCommand command = new SiteListSubCommand(registry, instances);

        @Test
        @DisplayName("says so when no sites are configured")
        void none() {
            when(registry.all()).thenReturn(List.of());

            command.execute(admin, mock(Client.class));

            assertTrue(messages().getLast().contains("No sites are configured."));
        }

        @Test
        @DisplayName("lists each site's policy, then each of its instances with world, state and occupants")
        void lists() {
            final Site site = mock(Site.class, RETURNS_DEEP_STUBS);
            when(site.getId()).thenReturn("camp");
            when(site.getPolicy().getMin()).thenReturn(0);
            when(site.getPolicy().getMax()).thenReturn(5);
            when(site.getPolicy().getCapacity()).thenReturn(8);
            final SiteKey key = SiteKey.of("camp");
            when(site.key()).thenReturn(key);
            when(registry.all()).thenReturn(List.of(site));
            camp.addOccupant(UUID.randomUUID());
            when(instances.forKey(key)).thenReturn(List.of(camp));

            command.execute(admin, mock(Client.class));

            final List<String> said = messages();
            assertEquals(2, said.size());
            assertTrue(said.get(0).contains("camp"));
            assertTrue(said.get(0).contains("min 0 max 5 cap 8"));
            assertTrue(said.get(1).contains("a1b2c3d4"));
            assertTrue(said.get(1).contains("sites/camp_1"));
            assertTrue(said.get(1).contains("READY"));
            assertTrue(said.get(1).contains("occupants: 1"));
        }
    }

    @Test
    @DisplayName("the commands are named for /site")
    void names() {
        assertEquals("delete", new SiteDeleteSubCommand(instances).getName());
        assertEquals("tp", new SiteTpSubCommand(instances).getName());
        assertEquals("list", new SiteListSubCommand(mock(SiteRegistry.class), instances).getName());
        assertNotEquals("", new SiteTpSubCommand(instances).getDescription());
    }

    private List<String> messages() {
        final List<String> said = new ArrayList<>();
        String next;
        while ((next = admin.nextMessage()) != null) {
            // Drop the colour codes between the pieces of a message
            said.add(next.replaceAll("\\u00a7.", ""));
        }
        return said;
    }

    private static SiteInstance instance(String idPrefix, String world) {
        return new SiteInstance(UUID.fromString(idPrefix + "-0000-0000-0000-000000000002"), SiteKey.of("camp", 2L),
                world, SiteInstance.State.READY);
    }
}
