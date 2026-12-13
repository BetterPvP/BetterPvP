package me.mykindos.betterpvp.progression.profession.mining.commands;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Setting the experience of a player whose profile this server does not hold answers instead of failing silently. */
class MiningExperienceCommandTest {

    @Test
    void aPlayerNotOnThisServerGetsAClearAnswer() {
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        final Client target = mock(Client.class);
        when(target.getUniqueId()).thenReturn(UUID.randomUUID());
        when(target.getName()).thenReturn("Steve");
        when(clients.search().offline("Steve")).thenReturn(CompletableFuture.completedFuture(Optional.of(target)));
        final ProfessionProfileManager profiles = mock(ProfessionProfileManager.class, RETURNS_DEEP_STUBS);
        final CommandSender sender = mock(CommandSender.class);

        new MiningExperienceCommand.SetMiningExperienceCommand(clients, mock(MiningHandler.class), profiles)
                .execute(sender, new String[]{"Steve", "100"});

        verify(sender, timeout(2_000)).sendMessage(any(Component.class));
        verify(profiles.getRepository(), never()).saveExperience(any(), any(), anyDouble());
    }
}
