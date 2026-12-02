package me.mykindos.betterpvp.core.quest.conversation;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseItemEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.event.InteractionPreExecuteEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A player in a conversation scrolls responses instead of acting")
class ConversationListenerTest {

    private final ConversationManager manager = mock(ConversationManager.class);
    private final ConversationListener listener = new ConversationListener(manager);
    private final Player talking = mock(Player.class);
    private final Player free = mock(Player.class);

    ConversationListenerTest() {
        when(manager.inConversation(talking)).thenReturn(true);
    }

    @Test
    @DisplayName("keys 1 to 3 pick a response, other hotbar moves scroll relative to the pinned slot")
    void hotbarMovesPickOrScroll() {
        final PlayerItemHeldEvent key2 = held(talking, 1);
        listener.onScroll(key2);
        listener.onScroll(held(talking, 4));
        listener.onScroll(held(talking, 8));
        listener.onScroll(held(talking, 5));

        verify(key2).setCancelled(true);
        verify(manager).select(talking, 1);
        verify(manager).scroll(talking, -1);
        verify(manager).scroll(talking, 1);
    }

    @Test
    @DisplayName("outside a conversation the hotbar moves normally")
    void outsideAConversationNothingChanges() {
        final PlayerItemHeldEvent event = held(free, 1);

        listener.onScroll(event);

        verify(event, never()).setCancelled(anyBoolean());
        verify(manager, never()).select(free, 1);
        verify(manager, never()).scroll(any(), anyInt());
    }

    @Test
    @DisplayName("interacting, using skills, items and abilities is cancelled only mid-conversation")
    void actionsAreCancelledMidConversation() {
        final PlayerInteractEvent interact = mock(PlayerInteractEvent.class);
        when(interact.getPlayer()).thenReturn(talking);
        final PlayerInteractEntityEvent interactEntity = mock(PlayerInteractEntityEvent.class);
        when(interactEntity.getPlayer()).thenReturn(talking);
        final PlayerUseSkillEvent skill = mock(PlayerUseSkillEvent.class);
        when(skill.getPlayer()).thenReturn(talking);
        final PlayerUseItemEvent item = mock(PlayerUseItemEvent.class);
        when(item.getPlayer()).thenReturn(talking);
        final InteractionPreExecuteEvent ability = ability(talking);
        final InteractionPreExecuteEvent freeAbility = ability(free);
        final InteractionPreExecuteEvent mobAbility = ability(mock(Zombie.class));
        final PlayerInteractEvent freeInteract = mock(PlayerInteractEvent.class);
        when(freeInteract.getPlayer()).thenReturn(free);

        listener.onInteract(interact);
        listener.onInteractEntity(interactEntity);
        listener.onUseSkill(skill);
        listener.onUseItem(item);
        listener.onItemAbility(ability);
        listener.onItemAbility(freeAbility);
        listener.onItemAbility(mobAbility);
        listener.onInteract(freeInteract);

        verify(interact).setCancelled(true);
        verify(interactEntity).setCancelled(true);
        verify(skill).setCancelled(true);
        verify(item).setCancelled(true);
        verify(ability).setCancelled(true);
        verify(freeAbility, never()).setCancelled(anyBoolean());
        verify(mobAbility, never()).setCancelled(anyBoolean());
        verify(freeInteract, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("nobody in a conversation deals or takes damage")
    void noDamageInAConversation() {
        final DamageEvent taken = damage(talking, free);
        final DamageEvent dealt = damage(free, talking);
        final DamageEvent unrelated = damage(free, free);

        listener.onDamage(taken);
        listener.onDamage(dealt);
        listener.onDamage(unrelated);

        verify(taken).setCancelled(true);
        verify(dealt).setCancelled(true);
        verify(unrelated, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("quitting ends the conversation")
    void quittingEndsTheConversation() {
        final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(talking);

        listener.onQuit(quit);

        verify(manager).end(talking);
    }

    private static PlayerItemHeldEvent held(Player player, int slot) {
        final PlayerItemHeldEvent event = mock(PlayerItemHeldEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getNewSlot()).thenReturn(slot);
        return event;
    }

    private static InteractionPreExecuteEvent ability(LivingEntity entity) {
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.getEntity()).thenReturn(entity);
        final InteractionPreExecuteEvent event = mock(InteractionPreExecuteEvent.class);
        when(event.getActor()).thenReturn(actor);
        return event;
    }

    private static DamageEvent damage(Player damagee, Player damager) {
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getDamagee()).thenReturn(damagee);
        when(event.getDamager()).thenReturn(damager);
        return event;
    }
}
