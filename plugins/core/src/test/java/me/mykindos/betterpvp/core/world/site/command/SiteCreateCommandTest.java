package me.mykindos.betterpvp.core.world.site.command;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.world.site.Party;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.StringReader;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.bukkit.configuration.file.YamlConfiguration.loadConfiguration;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@code /site create} opens an instance without sending anyone, handing back the place it reserved, and says which
 * world it opened. {@code /site} alone shows its sub-commands.
 */
@DisplayName("Opening a site from the command line")
class SiteCreateCommandTest {

    private static final String CATALOGUE = """
            harbour:
              world:
                clone: "templates/harbour"
              admission: open
            camp:
              world:
                slime: "camps/"
              lifecycle: OWNED
            """;

    private ServerMock server;
    private PlayerMock admin;
    private SiteInstances instances;
    private SiteCreateSubCommand create;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        admin = server.addPlayer("Admin");
        final SiteRegistry registry = new SiteRegistry(mock(Core.class));
        registry.load(loadConfiguration(new StringReader(CATALOGUE)));
        instances = mock(SiteInstances.class);
        create = new SiteCreateSubCommand(registry, instances);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private String reply() {
        final long deadline = System.currentTimeMillis() + 2_000;
        String message;
        while ((message = admin.nextMessage()) == null && System.currentTimeMillis() < deadline) {
            Thread.onSpinWait();
        }
        return message;
    }

    @Test
    @DisplayName("opens an instance, hands back its reservation, and names the world it opened")
    void opens() {
        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), SiteKey.of("harbour"), "sites/harbour/a1",
                SiteInstance.State.READY);
        when(instances.locate(eq(SiteKey.of("harbour")), any())).thenReturn(CompletableFuture.completedFuture(instance));

        create.execute(admin, mock(Client.class), "harbour");

        verify(instances).abandon(instance, Party.solo(admin.getUniqueId()));
        final String reply = reply();
        assertTrue(reply.contains(instance.getShortId()) && reply.contains("sites/harbour/a1"), reply);
    }

    @Test
    @DisplayName("an owner's id opens that owner's instance, and the console can open one too")
    void ownedFromTheConsole() {
        when(instances.locate(any(), any())).thenReturn(new CompletableFuture<>());

        create.execute(server.getConsoleSender(), new String[]{"camp", "42"});

        verify(instances).locate(eq(SiteKey.of("camp", 42L)), eq(Party.solo(new UUID(0L, 0L))));
    }

    @Test
    @DisplayName("says why when the instance couldn't be opened, and hands nothing back")
    void fails() {
        when(instances.locate(any(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("full")));

        create.execute(admin, mock(Client.class), "harbour");

        assertTrue(reply().contains("full"));
        verify(instances, never()).abandon(any(), any());
    }

    @Test
    @DisplayName("needs a site name it knows")
    void needsAKnownSite() {
        create.execute(admin, mock(Client.class));
        assertTrue(reply().contains("/site create"));

        create.execute(admin, mock(Client.class), "atlantis");
        assertTrue(reply().contains("atlantis"));
        verify(instances, never()).locate(any(), any());
    }

    @Test
    @DisplayName("completes site names from what was typed, and nothing after the name")
    void completes() {
        assertEquals(List.of("harbour"), create.processTabComplete(admin, new String[]{"HA"}));
        assertEquals(List.of(), create.processTabComplete(admin, new String[]{"harbour", ""}));
        assertEquals("create", create.getName());
        assertTrue(!create.getDescription().isEmpty());
    }

    @Test
    @DisplayName("/site alone lists its sub-commands, which are the only thing it completes")
    void root() {
        final Command root = new SiteCommand(create, new SiteDeleteSubCommand(instances),
                new SiteListSubCommand(mock(SiteRegistry.class), instances), new SiteTpSubCommand(instances));

        root.execute(admin, mock(Client.class));

        assertTrue(reply().contains("/site <list|create|tp|delete>"));
        assertEquals("site", root.getName());
        assertTrue(!root.getDescription().isEmpty());
        assertEquals(List.of("create", "delete", "list", "tp"),
                root.getSubCommands().stream().map(ICommand::getName).toList());
        assertEquals("SUBCOMMAND", root.getArgumentType(1));
        assertEquals("NONE", root.getArgumentType(2));
    }
}
