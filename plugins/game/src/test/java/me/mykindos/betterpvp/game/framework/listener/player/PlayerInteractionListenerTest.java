package me.mykindos.betterpvp.game.framework.listener.player;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.model.player.PlayerInteractionSettings;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * What players may do to the world: nothing while waiting for a match, and in a match only what the game's
 * interaction settings allow.
 */
@DisplayName("Interacting with the world")
class PlayerInteractionListenerTest {

    private final ServerController serverController = mock(ServerController.class);
    private final Domination game = mock(Domination.class, RETURNS_DEEP_STUBS);
    private PlayerInteractionListener listener;

    @BeforeEach
    void setUp() {
        doReturn(game).when(serverController).getCurrentGame();
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        listener = new PlayerInteractionListener(serverController);
    }

    @Test
    @DisplayName("while waiting or counting down, nobody breaks, places, drops, interacts, wears gear down or uses a skill")
    void theLobbyIsLocked() {
        for (GameState state : List.of(GameState.WAITING, GameState.STARTING)) {
            when(serverController.getCurrentState()).thenReturn(state);
            final BlockBreakEvent breaking = mock(BlockBreakEvent.class);
            final BlockPlaceEvent placing = mock(BlockPlaceEvent.class);
            final PlayerDropItemEvent dropping = mock(PlayerDropItemEvent.class);
            final PlayerInteractEvent interacting = mock(PlayerInteractEvent.class);
            final PlayerItemDamageEvent wearing = mock(PlayerItemDamageEvent.class);
            final DamageEvent damage = mock(DamageEvent.class);
            final PlayerUseSkillEvent skill = mock(PlayerUseSkillEvent.class);

            listener.onBlockBreak(breaking);
            listener.onBlockPlace(placing);
            listener.onItemDrop(dropping);
            listener.onInteract(interacting);
            listener.onDurabilityGeneric(wearing);
            listener.onDurability(damage);
            listener.onSkillUse(skill);

            for (Cancellable event : List.<Cancellable>of(breaking, placing, dropping, interacting, wearing, damage, skill)) {
                verify(event).setCancelled(true);
            }
        }
    }

    @Test
    @DisplayName("in a match that allows nothing, breaking, placing, dropping and wearing gear down are stopped")
    void aStrictMatchStopsEverything() {
        settings(PlayerInteractionSettings.builder().build());
        final BlockBreakEvent breaking = mock(BlockBreakEvent.class);
        final BlockPlaceEvent placing = mock(BlockPlaceEvent.class);
        final PlayerDropItemEvent dropping = mock(PlayerDropItemEvent.class);
        final PlayerItemDamageEvent wearing = mock(PlayerItemDamageEvent.class);
        final DamageEvent damage = mock(DamageEvent.class, RETURNS_DEEP_STUBS);
        final PlayerInteractEvent interacting = mock(PlayerInteractEvent.class);

        listener.onBlockBreak(breaking);
        listener.onBlockPlace(placing);
        listener.onItemDrop(dropping);
        listener.onDurabilityGeneric(wearing);
        listener.onDurability(damage);
        listener.onInteract(interacting);

        verify(breaking).setCancelled(true);
        verify(placing).setCancelled(true);
        verify(dropping).setCancelled(true);
        verify(wearing).setCancelled(true);
        verify(damage.getDurabilityParameters()).disableAllDurability();
        verify(damage, never()).setCancelled(anyBoolean());
        // Items can still be used, only the clicked block is left alone
        verify(interacting).setUseItemInHand(Event.Result.DEFAULT);
        verify(interacting).setUseInteractedBlock(Event.Result.DENY);
    }

    @Test
    @DisplayName("in a match that allows everything, nothing is stopped")
    void aLooseMatchAllowsEverything() {
        settings(PlayerInteractionSettings.builder().blockBreak(true).blockPlace(true).itemDrop(true)
                .itemDurability(true).blockInteract(true).inventoryClick(true).build());
        final BlockBreakEvent breaking = mock(BlockBreakEvent.class);
        final BlockPlaceEvent placing = mock(BlockPlaceEvent.class);
        final PlayerDropItemEvent dropping = mock(PlayerDropItemEvent.class);
        final PlayerItemDamageEvent wearing = mock(PlayerItemDamageEvent.class);
        final DamageEvent damage = mock(DamageEvent.class, RETURNS_DEEP_STUBS);
        final PlayerInteractEvent interacting = mock(PlayerInteractEvent.class);
        final PlayerUseSkillEvent skill = mock(PlayerUseSkillEvent.class);

        listener.onBlockBreak(breaking);
        listener.onBlockPlace(placing);
        listener.onItemDrop(dropping);
        listener.onDurabilityGeneric(wearing);
        listener.onDurability(damage);
        listener.onInteract(interacting);
        listener.onSkillUse(skill);

        for (Cancellable event : List.<Cancellable>of(breaking, placing, dropping, wearing, damage, interacting, skill)) {
            verify(event, never()).setCancelled(anyBoolean());
        }
        verify(damage.getDurabilityParameters(), never()).disableAllDurability();
        verify(interacting, never()).setUseInteractedBlock(Event.Result.DENY);
    }

    @Test
    @DisplayName("each setting only unlocks its own interaction")
    void eachSettingUnlocksItsOwn() {
        settings(PlayerInteractionSettings.builder().blockBreak(true).build());
        final BlockBreakEvent breaking = mock(BlockBreakEvent.class);
        final BlockPlaceEvent placing = mock(BlockPlaceEvent.class);

        listener.onBlockBreak(breaking);
        listener.onBlockPlace(placing);

        verify(breaking, never()).setCancelled(anyBoolean());
        verify(placing).setCancelled(true);
    }

    private void settings(PlayerInteractionSettings settings) {
        when(game.getConfiguration().getInteractionSettings()).thenReturn(settings);
    }

}
