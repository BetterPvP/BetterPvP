package me.mykindos.betterpvp.core.command.brigadier;

import com.google.inject.Injector;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.commands.SetProtectionCommand;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.command.brigadier.arguments.types.PlayerNameArgumentType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@DisplayName("/setprotection")
class SetProtectionCommandTest {

    @Test
    @DisplayName("saves the minutes as milliseconds, and refuses a negative time")
    void savesMinutes() throws CommandSyntaxException {
        initialiseArgumentTypes();
        final CommandFixtures fixtures = new CommandFixtures();
        final Client target = mock(Client.class);
        final Gamer gamer = mock(Gamer.class);
        when(target.getGamer()).thenReturn(gamer);
        when(target.getUniqueId()).thenReturn(UUID.randomUUID());
        when(target.getName()).thenReturn("Bob");
        when(fixtures.search.offline("Bob")).thenReturn(CompletableFuture.completedFuture(Optional.of(target)));
        final CommandSourceStack source = fixtures.source(fixtures.player("Alice", Rank.PLAYER, false));

        try (EnglishCommandMessages ignored = EnglishCommandMessages.open();
             MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);
             MockedStatic<BPvPArgumentTypes> types = Mockito.mockStatic(BPvPArgumentTypes.class)) {
            types.when(BPvPArgumentTypes::playerName).thenReturn(mock(PlayerNameArgumentType.class, Answers.CALLS_REAL_METHODS));
            final SetProtectionCommand command = new SetProtectionCommand(fixtures.clientManager, mock(EffectManager.class));
            command.setConfig(CommandFixtures.config("setprotection.requiredRank=PLAYER"));
            final CommandDispatcher<CommandSourceStack> dispatcher = CommandFixtures.dispatcher(command);

            dispatcher.execute("setprotection Bob 1.5", source);
            assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("setprotection Bob -1", source));
        }

        verify(gamer).saveProperty(GamerProperty.REMAINING_PVP_PROTECTION, 90_000L);
        verifyNoMoreInteractions(gamer);
    }

    /**
     * The argument types look up the Core plugin while the class initialises, so a stand-in plugin is in place for that once.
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
            BPvPArgumentTypes.playerName();
        }
    }
}
