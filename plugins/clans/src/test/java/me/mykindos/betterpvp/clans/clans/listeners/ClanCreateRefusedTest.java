package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanClaimRules;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandedElsewhereEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.clans.writer.ClanChangeFeed;
import me.mykindos.betterpvp.clans.clans.writer.ServiceClanWriter;
import me.mykindos.betterpvp.clans.clans.writer.WriterFixtures;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanCreateRefusedTest {

    private final Map<Long, Clan> held = new ConcurrentHashMap<>();
    private final List<Event> events = new CopyOnWriteArrayList<>();
    private final ClanRepository repository = mock(ClanRepository.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private Field serverField;
    private Object previousServer;
    private final RefusingBus bus = new RefusingBus();
    private ClanEventListener listener;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // The listener, writer and feed call events through Bukkit, so the server is swapped for one that records them
        final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> events.add(call.getArgument(0))).when(plugins).callEvent(any());
        when(server.getPluginManager()).thenReturn(plugins);
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, server);

        final Clans clans = mock(Clans.class, RETURNS_DEEP_STUBS);
        when(clans.isEnabled()).thenReturn(false);
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getObjects()).thenReturn(held);
        when(clanManager.getClanById(any())).thenAnswer(ask -> Optional.ofNullable(held.get(ask.<Long>getArgument(0))));
        doAnswer(call -> held.put(call.getArgument(0), call.getArgument(1))).when(clanManager)
                .addObject(any(), any());
        // Postgres never had the clan, as the service refused to make it
        when(repository.getName(any(Long.class))).thenReturn(Optional.empty());
        final ClanChangeFeed feed = WriterFixtures.clanChangeFeed(clans, clanManager, repository,
                () -> mock(CampPermissions.class), () -> mock(ClanBank.class));
        final ServiceClanWriter writer = WriterFixtures.serviceClanWriter(clans, bus, feed, repository);

        final CommandManager commands = mock(CommandManager.class);
        final ICommand clanCommand = mock(ICommand.class);
        when(clanCommand.getSubCommands()).thenReturn(new ArrayList<>());
        when(commands.getCommand("clan")).thenReturn(Optional.of(clanCommand));
        when(cooldowns.use(any(Player.class), eq("Create Clan"), anyDouble(), anyBoolean())).thenReturn(true);
        listener = new ClanEventListener(clans, clanManager, mock(ClientManager.class), commands, cooldowns,
                mock(OfflineMessagesHandler.class), writer, fixed(ClanEventConfig.read(new ExtendedYamlConfiguration())),
                mock(ClanClaimRules.class));
    }

    @SuppressWarnings("unchecked")
    private static <T> TypedConfig<T> fixed(T value) {
        final TypedConfig<T> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(value);
        return config;
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        serverField.set(null, previousServer);
    }

    @Test
    @DisplayName("A clan the service refused to make is let go quietly, and its creator can try again")
    void aRefusedCreateIsLetGoQuietly() {
        final Player creator = mock(Player.class, RETURNS_DEEP_STUBS);
        when(creator.getUniqueId()).thenReturn(UUID.randomUUID());
        when(creator.getName()).thenReturn("Steve");
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(42L);
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getMembers()).thenReturn(new ArrayList<>());

        listener.onClanCreate(new ClanCreateEvent(creator, clan));
        // The refusal arrives once the listener is done, as it would from the service. Answering while the listener
        // still used the same mocks let two threads stub them at once.
        bus.refuse();
        assertSame(Thread.currentThread(), bus.answeredOn, "nothing else touches the mocks while the listener runs");

        verify(cooldowns, timeout(2_000)).removeCooldown(creator, "Create Clan", true);
        // The usual word that it was made, and that the name was taken after all
        final ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        verify(creator, timeout(2_000).times(2)).sendMessage(told.capture());
        assertTrue(told.getAllValues().stream()
                .anyMatch(message -> message.toString().contains("clans.command.clan.create.already-exists")),
                told.getAllValues().toString());
        verify(repository, after(300).never()).getName(42L);
        assertFalse(held.containsKey(42L), "the clan was never made");
        assertTrue(events.stream().noneMatch(ClanDisbandedElsewhereEvent.class::isInstance),
                "a clan that never existed was not disbanded");
    }

    /**
     * Refuses every write, as the service does a create whose name another server just took. The refusal is held until
     * {@link #refuse()}, and then answers on the test's thread.
     */
    private static final class RefusingBus implements MessageBus {

        private final CompletableFuture<Void> refused = new CompletableFuture<>();
        private volatile Thread answeredOn;

        void refuse() {
            refused.complete(null);
        }

        @Override
        public void publish(@NotNull BusMessage message) {
        }

        @Override
        public @NotNull CompletableFuture<List<BusMessage>> request(@NotNull BusMessage message,
                                                                    @NotNull Duration timeout) {
            return refused.thenApply(ignored -> {
                answeredOn = Thread.currentThread();
                return List.of(message.replyWith(ClanReply.refused("A clan named Wolves already exists").toPayload()));
            });
        }

        @Override
        public void subscribe(@NotNull String topic, @NotNull Consumer<BusMessage> handler) {
        }

        @Override
        public void answer(@NotNull String topic, @NotNull Function<BusMessage, Optional<BusMessage>> responder) {
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
