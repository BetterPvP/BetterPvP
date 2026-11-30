package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.data.ClanDefaultValues;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandedElsewhereEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.writer.ClanChangeFeed;
import me.mykindos.betterpvp.clans.clans.writer.ServiceClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Creating a clan the Clans service refuses")
class ClanCreateTest {

    private final List<Object> events = new CopyOnWriteArrayList<>();
    private final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final Player creator = mock(Player.class);
    private final ServiceAnswer answer = new ServiceAnswer();
    private MockedStatic<Bukkit> bukkit;
    private ClanEventListener listener;

    @BeforeEach
    void setUp() {
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> events.add(call.getArgument(0))).when(plugins).callEvent(any());
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);

        when(creator.getUniqueId()).thenReturn(UUID.randomUUID());
        when(creator.getName()).thenReturn("Founder");
        when(creator.isOnline()).thenReturn(true);
        when(cooldowns.use(any(Player.class), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        when(clanManager.getClanById(anyLong())).thenReturn(Optional.empty());

        final CommandManager commands = mock(CommandManager.class);
        final ICommand clanCommand = mock(ICommand.class);
        when(clanCommand.getSubCommands()).thenReturn(List.of());
        when(commands.getCommand("clan")).thenReturn(Optional.of(clanCommand));

        final Clans clans = mock(Clans.class, RETURNS_DEEP_STUBS);
        when(clans.getInjector().getInstance(ClanDefaultValues.class)).thenReturn(mock(ClanDefaultValues.class));
        final ServiceClanWriter writer = new ServiceClanWriter(clans, answer, mock(ClanChangeFeed.class),
                mock(ClanRepository.class));
        listener = new ClanEventListener(clans, clanManager, mock(ClientManager.class), mock(InviteHandler.class),
                mock(WorldBlockHandler.class), commands, cooldowns, mock(OfflineMessagesHandler.class), writer);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("is not held here, the creator is told, and their cooldown is handed back")
    void aRefusedCreateLeavesNoClanBehind() {
        answer.reply = ClanReply.refused("A clan named Wolves already exists");
        final ClanCreateEvent event = new ClanCreateEvent(creator, wolves());

        listener.onClanCreate(event);

        assertFalse(event.whenCreated().join());

        verify(clanManager, never()).addObject(eq(77L), any());
        assertTrue(events.stream().noneMatch(ClanDisbandedElsewhereEvent.class::isInstance));
        verify(cooldowns).removeCooldown(creator, "Create Clan", true);
        final ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        verify(creator, atLeastOnce()).sendMessage(told.capture());
        assertTrue(told.getAllValues().stream().anyMatch(line -> line.toString().contains("create.refused")),
                "the creator is told it failed");
    }

    @Test
    @DisplayName("is held here once the service has it, and the creator leads it")
    void anAppliedCreateIsHeld() {
        answer.reply = ClanReply.applied(1L);
        final Clan clan = wolves();
        final ClanCreateEvent event = new ClanCreateEvent(creator, clan);

        listener.onClanCreate(event);

        assertTrue(event.whenCreated().join());
        verify(clanManager).addObject(77L, clan);
        verify(cooldowns, never()).removeCooldown(any(), anyString(), anyBoolean());
        assertEquals(ClanMember.MemberRank.LEADER, clan.getMembers().getFirst().getRank());
    }

    private static Clan wolves() {
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(77L);
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getMembers()).thenReturn(new ArrayList<>());
        return clan;
    }

    /** The Clans service, answering every write the same way. */
    private static final class ServiceAnswer implements MessageBus {

        private ClanReply reply;

        @Override
        public void publish(@NotNull BusMessage message) {
        }

        @Override
        public @NotNull CompletableFuture<List<BusMessage>> request(@NotNull BusMessage message,
                                                                    @NotNull Duration timeout) {
            return CompletableFuture.completedFuture(List.of(message.replyWith(reply.toPayload())));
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
