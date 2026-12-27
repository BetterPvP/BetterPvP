package me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.admin.BrigadierSetDominanceCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general.BrigadierUnclaimCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general.bank.BrigadierBankDepositSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general.bank.BrigadierBankSubCommand;
import me.mykindos.betterpvp.clans.clans.commands.subcommands.brigadier.general.bank.BrigadierBankWithdrawSubCommand;
import me.mykindos.betterpvp.clans.clans.events.ChunkUnclaimEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.commands.arguments.EnglishClanCommandMessages;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember.MemberRank;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Constructor;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("/clan subcommands")
class ClanSubCommandsTest {

    private final UUID id = UUID.randomUUID();
    private final ClientManager clientManager = mock(ClientManager.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final Client client = mock(Client.class);
    private final Gamer gamer = mock(Gamer.class);
    private final Clan clan = mock(Clan.class);
    private final Player player = mock(Player.class);
    private final CommandSourceStack source = mock(CommandSourceStack.class);
    private MockedStatic<Bukkit> bukkit;
    private EnglishClanCommandMessages messages;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        messages = EnglishClanCommandMessages.open();
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);

        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clientManager.search()).thenReturn(search);
        when(search.online(player)).thenReturn(client);
        when(client.hasRank(Rank.PLAYER)).thenReturn(true);
        when(client.getGamer()).thenReturn(gamer);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Alice");
        when(source.getSender()).thenReturn(player);
        when(source.getExecutor()).thenReturn(player);
        when(clan.getName()).thenReturn("Red");
        when(clanManager.getClanByPlayer(player)).thenReturn(Optional.of(clan));
        when(clanManager.getClanByPlayer(id)).thenReturn(Optional.of(clan));
        clanRank(MemberRank.RECRUIT);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        messages.close();
    }

    private void clanRank(MemberRank rank) {
        when(clan.getMember(id)).thenReturn(new ClanMember(id, rank, "Alice"));
    }

    private <T extends BrigadierCommand> T command(Class<T> type) throws ReflectiveOperationException {
        final Constructor<T> constructor = type.getDeclaredConstructor(ClientManager.class, ClanManager.class);
        constructor.setAccessible(true);
        final T command = constructor.newInstance(clientManager, clanManager);
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set(command.getName() + ".requiredRank", Rank.PLAYER.name());
        command.setConfig(config);
        return command;
    }

    private void run(BrigadierCommand command, String input) throws CommandSyntaxException {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.getRoot().addChild(command.build());
        dispatcher.execute(input, source);
    }

    @Test
    @DisplayName("a server admin needs the clan rank until they are administrating")
    void serverAdminNeedsClanRank() throws ReflectiveOperationException {
        final BrigadierCommand withdraw = command(BrigadierBankWithdrawSubCommand.class);
        when(player.isOp()).thenReturn(true);
        when(client.hasRank(Rank.ADMIN)).thenReturn(true);
        assertFalse(withdraw.requirement(source));

        when(client.isAdministrating()).thenReturn(true);
        assertTrue(withdraw.requirement(source));

        when(client.isAdministrating()).thenReturn(false);
        clanRank(MemberRank.ADMIN);
        assertTrue(withdraw.requirement(source));
    }

    @Test
    @DisplayName("a server admin running a command as someone else skips the clan rank")
    void executeAsSkipsClanRank() throws ReflectiveOperationException {
        final BrigadierCommand withdraw = command(BrigadierBankWithdrawSubCommand.class);
        when(source.getExecutor()).thenReturn(mock(Player.class));
        assertFalse(withdraw.requirement(source));

        when(client.hasRank(Rank.ADMIN)).thenReturn(true);
        assertTrue(withdraw.requirement(source));
    }

    @Test
    @DisplayName("a recruit can see the bank and deposit, but not withdraw")
    void recruitBankAccess() throws ReflectiveOperationException {
        assertTrue(command(BrigadierBankSubCommand.class).requirement(source));
        assertTrue(command(BrigadierBankDepositSubCommand.class).requirement(source));
        assertFalse(command(BrigadierBankWithdrawSubCommand.class).requirement(source));
    }

    @Test
    @DisplayName("a deposit moves exactly the amount, and nothing when the player can't afford it")
    void deposit() throws Exception {
        when(gamer.getBalance()).thenReturn(9000);
        when(clan.getBalance()).thenReturn(50);
        final BrigadierCommand deposit = command(BrigadierBankDepositSubCommand.class);

        run(deposit, "deposit 10000");
        verify(clan, never()).saveProperty(any(ClanProperty.class), any());
        verify(gamer, never()).saveProperty(any(GamerProperty.class), any());

        run(deposit, "deposit 9000");
        verify(clan).saveProperty(ClanProperty.BALANCE, 9050);
        verify(gamer).saveProperty(GamerProperty.BALANCE, 0);
    }

    @Test
    @DisplayName("a withdrawal moves exactly the amount, and nothing when the clan can't afford it")
    void withdraw() throws Exception {
        clanRank(MemberRank.ADMIN);
        when(gamer.getBalance()).thenReturn(50);
        when(clan.getBalance()).thenReturn(9000);
        final BrigadierCommand withdraw = command(BrigadierBankWithdrawSubCommand.class);

        run(withdraw, "withdraw 10000");
        verify(clan, never()).saveProperty(any(ClanProperty.class), any());
        verify(gamer, never()).saveProperty(any(GamerProperty.class), any());

        run(withdraw, "withdraw 9000");
        verify(clan).saveProperty(ClanProperty.BALANCE, 0);
        verify(gamer).saveProperty(GamerProperty.BALANCE, 9050);
    }

    @Test
    @DisplayName("administrating staff without a clan can unclaim the territory they stand on")
    void clanlessStaffUnclaim() throws Exception {
        final PluginManager pluginManager = mock(PluginManager.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
        when(clanManager.getClanByPlayer(player)).thenReturn(Optional.empty());
        when(clanManager.getClanByPlayer(id)).thenReturn(Optional.empty());
        when(clanManager.getClanByLocation(any())).thenReturn(Optional.of(clan));
        when(client.hasRank(Rank.ADMIN)).thenReturn(true);
        when(client.isAdministrating()).thenReturn(true);

        run(command(BrigadierUnclaimCommand.class), "unclaim");

        verify(pluginManager).callEvent(any(ChunkUnclaimEvent.class));
    }

    @ParameterizedTest(name = "{0} gives the executor''s clan {1} and the target {2}")
    @CsvSource({"50, 50, 0", "-50, 0, 50"})
    @DisplayName("set dominance favours the executor's clan when positive")
    void setDominance(double dominance, double expectedOwn, double expectedTarget) throws Exception {
        final Clan blue = mock(Clan.class);
        final ClanEnemy own = new ClanEnemy(blue, 10);
        final ClanEnemy theirs = new ClanEnemy(clan, 10);
        when(blue.getName()).thenReturn("Blue");
        when(clan.isEnemy(blue)).thenReturn(true);
        when(clan.getEnemy(blue)).thenReturn(Optional.of(own));
        when(blue.getEnemy(clan)).thenReturn(Optional.of(theirs));
        when(clanManager.getClanByName("Blue")).thenReturn(Optional.of(blue));
        when(clanManager.getRepository()).thenReturn(mock(ClanRepository.class));

        run(command(BrigadierSetDominanceCommand.class), "setdominance Blue " + dominance);

        assertEquals(expectedOwn, own.getDominance());
        assertEquals(expectedTarget, theirs.getDominance());
    }
}
