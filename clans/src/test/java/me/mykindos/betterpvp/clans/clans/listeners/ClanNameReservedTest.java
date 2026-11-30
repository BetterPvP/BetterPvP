package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRulesConfig;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommand;
import me.mykindos.betterpvp.clans.clans.commands.CommandFixtures;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A clan may not be named after a {@code /clan} sub-command or alias, and any other name is let through.
 */
class ClanNameReservedTest {

    @ParameterizedTest
    @ValueSource(strings = {"C263290", "Wolves", "Abc"})
    @DisplayName("An ordinary clan name is not refused as a sub-command name")
    void anOrdinaryNameIsNotRefused(String name) {
        assertFalse(refused(name), name + " was refused as a sub-command name");
    }

    @ParameterizedTest
    @ValueSource(strings = {"claim", "Home", "help"})
    @DisplayName("A sub-command name or alias is refused")
    void aSubCommandNameIsRefused(String name) {
        assertTrue(refused(name), name + " was let through");
    }

    @Test
    @DisplayName("/clan create with an ordinary name hands create that name, and the name isn't refused")
    void clanCreateWithAnOrdinaryName() {
        final Clans clans = mock(Clans.class, RETURNS_DEEP_STUBS);
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        final ClanCommand clanCommand = CommandFixtures.clanCommand(clans, clanManager, mock(ClientManager.class));
        final CommandManager commands = MenuProbe.build(CommandManager.class);
        commands.addObject("clan", clanCommand);
        final String[] typed = {"create", "C263290"};

        final ICommand resolved = commands.getCommand("clan", typed).orElseThrow();
        final String[] handed = commands.argumentsFor("clan", typed, resolved);

        assertEquals("create", resolved.getName());
        assertArrayEquals(new String[]{"C263290"}, handed);
        assertFalse(refused(handed[0]), handed[0] + " was refused as a sub-command name");
    }

    private static boolean refused(String clanName) {
        final Clans clans = mock(Clans.class, RETURNS_DEEP_STUBS);
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        final ClientManager clientManager = mock(ClientManager.class);
        final CommandManager commands = mock(CommandManager.class);
        final ClanCommand clanCommand = CommandFixtures.clanCommand(clans, clanManager, clientManager);
        when(commands.getCommand("clan")).thenReturn(Optional.of(clanCommand));
        // Stops right after the name check, so nothing else of the creation runs
        final CooldownManager cooldowns = mock(CooldownManager.class);
        when(cooldowns.use(any(Player.class), any(String.class), anyDouble(), anyBoolean())).thenReturn(false);

        final ClanEventListener listener = new ClanEventListener(clans, clanManager, clientManager,
                mock(InviteHandler.class), mock(WorldBlockHandler.class), commands, cooldowns,
                mock(OfflineMessagesHandler.class), mock(ClanWriter.class),
                fixed(ClanRulesConfig.read(new ExtendedYamlConfiguration())),
                fixed(ClanEventConfig.read(new ExtendedYamlConfiguration())));
        final Player creator = mock(Player.class, RETURNS_DEEP_STUBS);
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getName()).thenReturn(clanName);

        listener.onClanCreate(new ClanCreateEvent(creator, clan));

        final ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        verify(creator, atLeast(0)).sendMessage(told.capture());
        return told.getAllValues().stream()
                .anyMatch(message -> message.toString().contains("clans.command.clan.create.invalid-name"));
    }

    @SuppressWarnings("unchecked")
    private static <T> TypedConfig<T> fixed(T value) {
        final TypedConfig<T> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(value);
        return config;
    }

}
