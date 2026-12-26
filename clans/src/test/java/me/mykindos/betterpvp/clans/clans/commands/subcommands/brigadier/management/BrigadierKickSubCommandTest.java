package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.management;

import com.google.inject.Injector;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanKickMemberEvent;
import me.mykindos.betterpvp.clans.commands.arguments.BPvPClansArgumentTypes;
import me.mykindos.betterpvp.clans.commands.arguments.EnglishClanCommandMessages;
import me.mykindos.betterpvp.clans.commands.arguments.exceptions.ClanArgumentException;
import me.mykindos.betterpvp.clans.commands.arguments.types.member.ClanMemberArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.member.LowerRankMemberArgument;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("/clan kick")
class BrigadierKickSubCommandTest {

    private final ClientManager clientManager = mock(ClientManager.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final PluginManager pluginManager = mock(PluginManager.class);
    private final Client client = mock(Client.class);
    private final Clan clan = mock(Clan.class);
    private final Player player = mock(Player.class);
    private final CommandSourceStack source = mock(CommandSourceStack.class);
    private final ClanMember bob = new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.RECRUIT, "Bob");
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<BPvPClansArgumentTypes> argumentTypes;
    private EnglishClanCommandMessages messages;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws CommandSyntaxException {
        messages = EnglishClanCommandMessages.open();
        initialiseArgumentTypes();
        argumentTypes = Mockito.mockStatic(BPvPClansArgumentTypes.class);
        argumentTypes.when(BPvPClansArgumentTypes::clanMember).thenReturn(new ClanMemberArgument(clanManager));
        argumentTypes.when(BPvPClansArgumentTypes::lowerRankClanMember).thenReturn(new LowerRankMemberArgument(clanManager));

        final UUID id = UUID.randomUUID();
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);

        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clientManager.search()).thenReturn(search);
        when(search.online(player)).thenReturn(client);
        when(client.hasRank(Rank.PLAYER)).thenReturn(true);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Alice");
        when(source.getSender()).thenReturn(player);
        when(source.getExecutor()).thenReturn(player);
        when(clan.getMember(id)).thenReturn(new ClanMember(id, ClanMember.MemberRank.ADMIN, "Alice"));
        when(clan.getMemberByName("Bob")).thenReturn(Optional.of(bob));
        when(clanManager.getClanByPlayer(player)).thenReturn(Optional.of(clan));
        when(clanManager.getClanByPlayer(id)).thenReturn(Optional.of(clan));

        final BrigadierKickSubCommand command = new BrigadierKickSubCommand(clientManager, clanManager);
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("kick.requiredRank", Rank.PLAYER.name());
        command.setConfig(config);
        dispatcher.getRoot().addChild(command.build());
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        argumentTypes.close();
        messages.close();
    }

    /**
     * The argument types look up their plugin while the class initialises, so a stand-in plugin is in place for that once.
     */
    private static void initialiseArgumentTypes() {
        try (MockedStatic<JavaPlugin> plugins = Mockito.mockStatic(JavaPlugin.class)) {
            final Injector injector = mock(Injector.class);
            when(injector.getInstance(any(Class.class))).thenAnswer(invocation -> mock(invocation.<Class<?>>getArgument(0)));
            plugins.when(() -> JavaPlugin.getPlugin(any())).thenAnswer(invocation -> {
                final Object plugin = mock(invocation.<Class<?>>getArgument(0));
                if (plugin instanceof BPvPPlugin bpvp) {
                    when(bpvp.getInjector()).thenReturn(injector);
                }
                return plugin;
            });
            BPvPClansArgumentTypes.clanMember();
        }
    }

    /**
     * Runs the command up to its kick event. The sound after it needs the sound registry of a running server.
     */
    private void assertKicksBob() throws CommandSyntaxException {
        doThrow(new KickReached()).when(pluginManager).callEvent(any());
        assertThrows(KickReached.class, () -> dispatcher.execute("kick Bob", source));
        final ArgumentCaptor<Event> event = ArgumentCaptor.forClass(Event.class);
        verify(pluginManager).callEvent(event.capture());
        assertSame(bob, ((ClanKickMemberEvent) event.getValue()).getClanMember());
    }

    private static final class KickReached extends RuntimeException {
    }

    @Test
    @DisplayName("a clan admin kicks a lower ranked member")
    void kicksMember() throws CommandSyntaxException {
        assertKicksBob();

        verify(clanManager).targetIsLowerRankThrow(any(), any());
    }

    @Test
    @DisplayName("an administrating client can kick any rank")
    void administratingKicksAnyone() throws CommandSyntaxException {
        when(client.isAdministrating()).thenReturn(true);
        doThrow(new IllegalStateException("rank was checked")).when(clanManager).targetIsLowerRankThrow(any(), any());

        assertKicksBob();
    }

    @Test
    @DisplayName("a member in enemy territory can't be kicked")
    void refusesInEnemyTerritory() {
        final Player bobPlayer = mock(Player.class);
        final Location location = mock(Location.class);
        final Clan enemy = mock(Clan.class);
        when(bobPlayer.getLocation()).thenReturn(location);
        bukkit.when(() -> Bukkit.getPlayer(bob.getUuid())).thenReturn(bobPlayer);
        when(clanManager.getClanByLocation(location)).thenReturn(Optional.of(enemy));
        when(clan.isEnemy(enemy)).thenReturn(true);

        final CommandSyntaxException refused = assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("kick Bob", source));

        assertSame(ClanArgumentException.TARGET_MEMBER_IN_ENEMY_TERRITORY, refused.getType());
        verify(pluginManager, never()).callEvent(any());
    }

    @Test
    @DisplayName("without a clan there is no form to use, so it is an unknown command")
    void unknownWithoutClan() {
        when(client.hasRank(Rank.ADMIN)).thenReturn(true);
        when(clanManager.getClanByPlayer(player)).thenReturn(Optional.empty());

        final CommandSyntaxException refused = assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("kick", source));

        assertEquals(CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand(), refused.getType());
    }
}
