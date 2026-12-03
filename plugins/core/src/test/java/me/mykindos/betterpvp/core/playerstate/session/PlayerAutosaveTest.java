package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.core.Core;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A save the store turns down means this server no longer owns the player, so the player is sent back. */
class PlayerAutosaveTest {

    private final UUID id = UUID.randomUUID();
    private final PlayerHandoff handoff = mock(PlayerHandoff.class);
    private final Player player = mock(Player.class);

    @Test
    void anAutosaveTheStoreTurnsDownSendsThePlayerBack() {
        when(handoff.save(player)).thenReturn(CompletableFuture.completedFuture(false));

        autosave();

        verify(player).kick(any(Component.class));
    }

    @Test
    void anAutosaveThatLandsLeavesThePlayerBe() {
        when(handoff.save(player)).thenReturn(CompletableFuture.completedFuture(true));

        autosave();

        verify(player, never()).kick(any(Component.class));
    }

    private void autosave() {
        when(handoff.isActive()).thenReturn(true);
        when(handoff.owned()).thenReturn(Set.of(id));
        when(player.getName()).thenReturn("Steve");
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
            // A plugin that is not enabled runs main-thread tasks in place
            new PlayerHandoffListener(mock(Core.class), handoff).autosave();
        }
    }
}
