package me.mykindos.betterpvp.core.client.offlinemessages;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Offline messages: a message sent while a player is away is saved against them, shown in chat when they next log in,
 * and listed in a menu for staff looking back over a period.
 */
class OfflineMessagesTest {

    private static final AtomicLong IDS = new AtomicLong(9_000);

    private static Database database;

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final Core core = mock(Core.class);
    private OfflineMessagesRepository repository;
    private OfflineMessagesHandler handler;
    private PlayerMock player;
    private Client client;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "offlinemessages");
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        repository = new OfflineMessagesRepository(database);
        handler = new OfflineMessagesHandler(core, repository);
        player = server.addPlayer("Alex");
        final long id = IDS.incrementAndGet();
        final String uuid = player.getUniqueId().toString();
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid, "Alex");
        client = new Client(id, new Gamer(id, uuid), uuid, "Alex", Rank.PLAYER);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A message is formatted, saved against the player and read back newest first with its action")
    void savedAndReadBack() {
        handler.sendOfflineMessage(player.getUniqueId(), OfflineMessage.Action.CLAN_KICK, "Kicked from %s", "Wolves");
        handler.sendOfflineMessage(player.getUniqueId(), OfflineMessage.Action.PUNISHMENT, "Muted");
        database.getDslContext().execute("INSERT INTO offline_messages (client, time_sent, action, message) VALUES (?, ?, ?, ?)",
                client.getId(), System.currentTimeMillis() + 1_000, "SOMETHING_NEW", "From a newer server");

        final List<OfflineMessage> messages = repository.getOfflineMessagesForClient(client.getId(), 0).join();

        assertEquals(3, messages.size());
        assertTrue(messages.stream().anyMatch(message -> message.getRawContent().equals("Kicked from Wolves")
                && message.getAction() == OfflineMessage.Action.CLAN_KICK));
        assertTrue(messages.stream().allMatch(message -> message.getClient().equals(player.getUniqueId())));
        // An action this server doesn't know reads as other
        assertTrue(messages.stream().anyMatch(message -> message.getAction() == OfflineMessage.Action.OTHER));
        assertSame(OfflineMessage.Action.OFFLINE_DEATH, OfflineMessage.Action.fromString("offline_death"));
    }

    @Test
    @DisplayName("Only messages since the last login are new, and logging in shows up to ten of them in chat")
    void loginShowsNewMessages() {
        final long lastLogin = System.currentTimeMillis() - 1;
        database.getDslContext().execute("INSERT INTO offline_messages (client, time_sent, action, message) VALUES (?, ?, ?, ?)",
                client.getId(), lastLogin - 60_000, "OTHER", "Before you left");
        for (int i = 0; i < 12; i++) {
            handler.sendOfflineMessage(player.getUniqueId(), OfflineMessage.Action.OTHER, "Message %d", i);
        }
        client.putProperty(ClientProperty.LAST_LOGIN.name(), lastLogin, true);

        assertEquals(12, repository.getNewOfflineMessagesForClient(client).join().size());
        handler.onLogin(client, player);
        final List<Component> received = new ArrayList<>();
        eventually(() -> {
            final Component message = player.nextComponentMessage();
            if (message != null) {
                received.add(message);
            }
            return received.size() == 12;
        });

        assertEquals("core.client.offlinemessages.login", key(received.getFirst()));
        assertTrue(plain(received.get(1)).contains("Message"));
        assertTrue(plain(received.getLast()).contains("/offlinemessages"));
    }

    @Test
    @DisplayName("Logging in with nothing new says nothing")
    void loginWithNothingNew() {
        client.putProperty(ClientProperty.LAST_LOGIN.name(), System.currentTimeMillis(), true);

        handler.onLogin(client, player);

        assertTrue(repository.getNewOfflineMessagesForClient(client).join().isEmpty());
        assertNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("Looking back over a period opens a menu of its messages, or says there are none")
    void menuOfMessages() {
        handler.showMenuForMessagesForClientAfterTime(player, client, 0);
        assertEquals("core.client.offlinemessages.none", key(player.nextComponentMessage()));

        handler.sendOfflineMessage(player.getUniqueId(), OfflineMessage.Action.CLAN_PILLAGE, "<red>Pillaged");
        handler.showMenuForMessagesForClientAfterTime(player, client, 0);

        final Inventory shown = MenuWindows.shown(player);
        assertEquals(Material.GOAT_HORN, shown.getItem(10).getType());
    }

    @Test
    @DisplayName("A failed lookup tells the player there was an error")
    void failedLookup() {
        final OfflineMessagesRepository broken = mock(OfflineMessagesRepository.class);
        when(broken.getOfflineMessagesForClient(client.getId(), 0))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("database down")));

        new OfflineMessagesHandler(core, broken).showMenuForMessagesForClientAfterTime(player, client, 0);

        assertEquals("core.client.offlinemessages.error", key(player.nextComponentMessage()));
    }

    private static void eventually(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("timed out waiting");
            }
            Thread.onSpinWait();
        }
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
