package me.mykindos.betterpvp.core.command.commands.admin.zone;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryRecord;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@code /zone discovery}: staff list, add, remove and reset a player's zone discoveries by name and zone key, and tab
 * completion offers online players and discoverable zones.
 */
class ZoneDiscoveryCommandsTest {

    private ServerMock server;
    private PlayerMock admin;
    private Client adminClient;
    private Client alex;
    private Zone market;
    private final ClientManager clients = mock(ClientManager.class);
    private final SearchEngineHuman<Client> search = mock(SearchEngineHuman.class);
    private final ZoneDiscoveryService discoveries = mock(ZoneDiscoveryService.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private ZoneDiscoveryListSubCommand list;
    private ZoneDiscoveryAddSubCommand add;
    private ZoneDiscoveryRemoveSubCommand remove;
    private ZoneDiscoveryResetSubCommand reset;
    private ZoneDiscoverySubCommand discovery;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        admin = server.addPlayer("Admin");
        adminClient = client(admin.getUniqueId(), "Admin");
        alex = client(UUID.randomUUID(), "Alex");
        market = zone("spawn:market", true);
        final Zone docks = zone("spawn:docks", false);
        when(zones.getAllZones()).thenReturn(List.of(market, docks));
        when(zones.getZone(Key.key("spawn:market"))).thenReturn(Optional.of(market));
        when(zones.getZone(Key.key("spawn:nowhere"))).thenReturn(Optional.empty());
        when(clients.search(any(CommandSender.class))).thenReturn(search);
        when(search.offline("Alex")).thenReturn(CompletableFuture.completedFuture(Optional.of(alex)));
        when(search.offline("Nobody")).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(discoveries.addManual(alex, market)).thenReturn(CompletableFuture.completedFuture(null));
        when(discoveries.remove(alex, market)).thenReturn(CompletableFuture.completedFuture(null));
        when(discoveries.reset(alex)).thenReturn(CompletableFuture.completedFuture(null));
        // Disabled, so the replies run straight away rather than on the next tick
        final Core core = mock(Core.class);
        list = new ZoneDiscoveryListSubCommand(clients, discoveries, zones, core);
        add = new ZoneDiscoveryAddSubCommand(clients, discoveries, zones, core);
        remove = new ZoneDiscoveryRemoveSubCommand(clients, discoveries, zones, core);
        reset = new ZoneDiscoveryResetSubCommand(clients, discoveries, zones, core);
        discovery = new ZoneDiscoverySubCommand(list, add, remove, reset);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Listing shows each discovered zone with when it was found, or that there are none")
    void listing() {
        when(discoveries.list(alex)).thenReturn(CompletableFuture.completedFuture(List.of(
                new ZoneDiscoveryRecord("spawn:market", "Market", LocalDateTime.of(2026, 11, 3, 14, 5)))));
        final Client bob = client(UUID.randomUUID(), "Bob");
        when(search.offline("Bob")).thenReturn(CompletableFuture.completedFuture(Optional.of(bob)));
        when(discoveries.list(bob)).thenReturn(CompletableFuture.completedFuture(List.of()));

        list.execute(admin, adminClient, "list");
        list.execute(admin, adminClient, "list", "Nobody");
        list.execute(admin, adminClient, "list", "Alex");
        list.execute(admin, adminClient, "Bob");

        assertEquals(List.of(
                "Usage: /zone discovery list <player>",
                "Player Nobody was not found.",
                "Alex has discovered 1 zone(s):",
                "  Market (spawn:market) 2026-11-03 14:05",
                "Bob has not discovered any zones."), lines());
        assertEquals("list", list.getName());
        assertEquals("PLAYER", list.getArgumentType(1));
        assertEquals("NONE", list.getArgumentType(2));
    }

    @Test
    @DisplayName("Adding and removing need a player and a known zone, then record or drop that one discovery")
    void addingAndRemoving() {
        add.execute(admin, adminClient, "add", "Alex");
        add.execute(admin, adminClient, "Alex", "spawn:nowhere");
        add.execute(admin, adminClient, "Alex", "Not A Key!");
        add.execute(admin, adminClient, "Nobody", "spawn:market");
        add.execute(admin, adminClient, "add", "Alex", "spawn:market");
        remove.execute(admin, adminClient, "remove");
        remove.execute(admin, adminClient, "Alex", "spawn:nowhere");
        remove.execute(admin, adminClient, "Nobody", "spawn:market");
        remove.execute(admin, adminClient, "Alex", "spawn:market");

        assertEquals(List.of(
                "Usage: /zone discovery add <player> <zoneKey>",
                "Unknown zone spawn:nowhere.",
                "Unknown zone Not A Key!.",
                "Player Nobody was not found.",
                "Added discovery spawn:market to Alex.",
                "Usage: /zone discovery remove <player> <zoneKey>",
                "Unknown zone spawn:nowhere.",
                "Player Nobody was not found.",
                "Removed discovery spawn:market from Alex."), lines());
        verify(discoveries).addManual(alex, market);
        verify(discoveries).remove(alex, market);
        assertEquals("ZONE", add.getArgumentType(2));
        assertEquals("ZONE", remove.getArgumentType(2));
        assertEquals("NONE", remove.getArgumentType(3));
    }

    @Test
    @DisplayName("Resetting clears every discovery of a player that exists")
    void resetting() {
        reset.execute(admin, adminClient);
        reset.execute(admin, adminClient, "reset", "Nobody");
        reset.execute(admin, adminClient, "Alex");

        assertEquals(List.of(
                "Usage: /zone discovery reset <player>",
                "Player Nobody was not found.",
                "Reset all zone discoveries for Alex."), lines());
        verify(discoveries).reset(alex);
        verify(discoveries, never()).reset(adminClient);
        assertEquals("NONE", reset.getArgumentType(2));
    }

    @Test
    @DisplayName("The group prints its usage and completes its leaves, then players, then discoverable zones")
    void groupAndCompletion() {
        discovery.execute(admin, adminClient);
        assertEquals(List.of("Usage: /zone discovery <list|add|remove|reset> <player>"), lines());

        assertEquals(List.of("list", "add", "remove", "reset"), discovery.processTabComplete(admin, new String[]{}));
        assertEquals(List.of("remove", "reset"), discovery.processTabComplete(admin, new String[]{"re"}));
        assertEquals(List.of("Admin"), discovery.processTabComplete(admin, new String[]{"add", "ad"}));
        // Only the discoverable zone is offered
        assertEquals(List.of("spawn:market"), discovery.processTabComplete(admin, new String[]{"add", "Alex", "spawn"}));
        assertTrue(discovery.processTabComplete(admin, new String[]{"teleport", "x"}).isEmpty());
        assertTrue(add.processTabComplete(admin, new String[]{}).isEmpty());
        assertTrue(add.processTabComplete(admin, new String[]{"Alex", "spawn:market", "x"}).isEmpty());
        assertEquals("discovery", discovery.getName());
        assertEquals("SUBCOMMAND", discovery.getArgumentType(1));
    }

    private static Zone zone(String key, boolean discoverable) {
        final Zone zone = mock(Zone.class);
        when(zone.getKey()).thenReturn(Key.key(key));
        when(zone.isDiscoverable()).thenReturn(discoverable);
        return zone;
    }

    private static Client client(UUID id, String name) {
        return new Client(1, new Gamer(1, id.toString()), id.toString(), name, Rank.ADMIN);
    }

    /**
     * The text of each reply, tags stripped. The replies pass their English text as a translation key, which no bundle
     * has, so the text is read from the key.
     */
    private List<String> lines() {
        final List<String> lines = new ArrayList<>();
        Component message;
        while ((message = admin.nextComponentMessage()) != null) {
            lines.add(MiniMessage.miniMessage().stripTags(text(message)));
        }
        return lines;
    }

    private static String text(Component component) {
        String text = component instanceof TranslatableComponent translatable && !translatable.key().equals("Zones")
                ? translatable.key() : null;
        for (Component child : component.children()) {
            final String found = text(child);
            if (found != null) {
                text = found;
            }
        }
        return text;
    }
}
