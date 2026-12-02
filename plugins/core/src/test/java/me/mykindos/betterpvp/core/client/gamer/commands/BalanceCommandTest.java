package me.mykindos.betterpvp.core.client.gamer.commands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.framework.economy.ledger.InProcessLedger;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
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
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@code /balance}: a player sees their coins, and an admin gives, sets or reads another player's through the ledger,
 * which reports back when it cannot take the change.
 */
class BalanceCommandTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private ClientManager clients;
    private final List<LedgerPosting> journal = new ArrayList<>();
    private PlayerMock admin;
    private PlayerMock target;
    private Client adminClient;
    private Client targetClient;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        clients = mock(ClientManager.class);
        final SearchEngineHuman<Client> search = mock(SearchEngineHuman.class);
        when(clients.search(any())).thenReturn(search);
        when(search.offline(anyString())).thenReturn(inline(Optional.empty()));

        admin = server.addPlayer("Admin");
        target = server.addPlayer("Target");
        adminClient = client(admin, Rank.ADMIN);
        targetClient = client(target, Rank.PLAYER);
        targetClient.getGamer().saveProperty(GamerProperty.BALANCE, 1_000);
        when(search.offline("Target")).thenReturn(inline(Optional.of(targetClient)));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A player sees their own balance, and the command answers to bal and money")
    void aPlayerSeesTheirBalance() {
        final BalanceCommand command = command(new InProcessLedger(journal::add));

        command.execute(target, targetClient);

        assertEquals(List.of("core.command.balance.view"), keys(target));
        assertTrue(command.getAliases().containsAll(List.of("bal", "money")));
        assertEquals(List.of("give", "set", "get"), command.getSubCommands().stream().map(ICommand::getName).toList());
    }

    @Test
    @DisplayName("Giving adds coins through the ledger and tells both players")
    void givingAddsCoins() {
        final BalanceCommand command = command(new InProcessLedger(journal::add));

        sub(command, "give").execute(admin, adminClient, "Target", "250");

        assertEquals(1_250, targetClient.getGamer().getBalance());
        assertEquals(1, journal.size());
        assertEquals(List.of("core.command.balance.give.success"), keys(admin));
        assertEquals(List.of("core.command.balance.pay.received"), keys(target));
    }

    @Test
    @DisplayName("Setting moves the balance to the amount, up or down, and setting it to what it is posts nothing")
    void settingMovesTheBalance() {
        final BalanceCommand command = command(new InProcessLedger(journal::add));

        sub(command, "set").execute(admin, adminClient, "Target", "400");
        assertEquals(400, targetClient.getGamer().getBalance());
        sub(command, "set").execute(admin, adminClient, "Target", "900");
        assertEquals(900, targetClient.getGamer().getBalance());
        sub(command, "set").execute(admin, adminClient, "Target", "900");

        assertEquals(2, journal.size());
        assertEquals(List.of("core.command.balance.set.success", "core.command.balance.set.success",
                "core.command.balance.set.success"), keys(admin));
    }

    @Test
    @DisplayName("Reading another player's balance needs a name, and each sub-command reports bad input")
    void badInputIsReported() {
        final BalanceCommand command = command(new InProcessLedger(journal::add));

        sub(command, "get").execute(admin, adminClient, "Target");
        sub(command, "get").execute(admin, adminClient);
        sub(command, "get").execute(admin, adminClient, "Nobody");
        sub(command, "give").execute(admin, adminClient, "Target");
        sub(command, "give").execute(admin, adminClient, "Target", "lots");
        sub(command, "give").execute(admin, adminClient, "Nobody", "5");
        sub(command, "set").execute(admin, adminClient);
        sub(command, "set").execute(admin, adminClient, "Target", "lots");
        sub(command, "set").execute(admin, adminClient, "Nobody", "5");

        assertEquals(List.of("core.command.balance.get.success", "core.command.balance.get.usage",
                "core.command.balance.player_not_found", "core.command.balance.give.usage",
                "core.command.balance.invalid_number", "core.command.balance.player_not_found",
                "core.command.balance.set.usage", "core.command.balance.invalid_number",
                "core.command.balance.player_not_found"), keys(admin));
        assertEquals(Rank.ADMIN, sub(command, "get").getRequiredRank());
        assertEquals("PLAYER", sub(command, "set").getArgumentType(1));
        assertEquals("NONE", sub(command, "give").getArgumentType(2));
    }

    @Test
    @DisplayName("When the ledger does not answer, nothing changes and the admin is told")
    void anUnavailableLedgerChangesNothing() {
        final Ledger ledger = mock(Ledger.class);
        final CompletableFuture<LedgerReceipt> unavailable =
                CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
        when(ledger.post(any(), any())).thenReturn(unavailable);
        when(ledger.move(any(), any(), Mockito.anyLong(), anyString())).thenReturn(unavailable);
        when(ledger.open(any(Gamer.class))).thenReturn(unavailable);
        final BalanceCommand command = command(ledger);

        sub(command, "give").execute(admin, adminClient, "Target", "250");
        sub(command, "set").execute(admin, adminClient, "Target", "5");

        assertEquals(1_000, targetClient.getGamer().getBalance());
        assertEquals(List.of("core.ledger.unavailable", "core.ledger.unavailable"), keys(admin));
    }

    private BalanceCommand command(Ledger ledger) {
        return new ConstructorGraph(Map.of(ClientManager.class, clients, Ledger.class, ledger)).get(BalanceCommand.class);
    }

    private static ICommand sub(BalanceCommand command, String name) {
        return command.getSubCommand(name).orElseThrow();
    }

    /** A finished lookup whose async steps run on the test thread, where Core's plugin lookup is stubbed. */
    private static <T> CompletableFuture<T> inline(T value) {
        final CompletableFuture<T> future = new CompletableFuture<>() {
            @Override
            public Executor defaultExecutor() {
                return Runnable::run;
            }

            @Override
            public <U> CompletableFuture<U> newIncompleteFuture() {
                return new CompletableFuture<>();
            }
        };
        future.complete(value);
        return future;
    }

    private static Client client(PlayerMock player, Rank rank) {
        final String uuid = player.getUniqueId().toString();
        final long id = player.getName().hashCode();
        return new Client(id, new Gamer(id, uuid), uuid, player.getName(), rank);
    }

    private static List<String> keys(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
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
