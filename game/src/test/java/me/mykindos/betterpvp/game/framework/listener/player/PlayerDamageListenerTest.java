package me.mykindos.betterpvp.game.framework.listener.player;

import me.mykindos.betterpvp.core.combat.death.events.CustomDeathEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.player.event.ParticipantDeathEvent;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Event;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Damage in a match: nobody is hurt in the lobby, the dead can't be hit, targeted or caught in an area skill, and a
 * death that leaves one side standing ends the match.
 */
@DisplayName("Damage in a match")
class PlayerDamageListenerTest {

    private final ServerController serverController = mock(ServerController.class);
    private final PlayerController playerController = mock(PlayerController.class);
    private final Domination game = mock(Domination.class);
    private ServerMock server;
    private PlayerMock alive;
    private PlayerMock dead;
    private PlayerDamageListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alive = participant(true);
        dead = participant(false);
        doReturn(game).when(serverController).getCurrentGame();
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        listener = new PlayerDamageListener(playerController, serverController);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("nobody is hurt while waiting or counting down")
    void nobodyIsHurtInTheLobby() {
        for (GameState state : List.of(GameState.WAITING, GameState.STARTING)) {
            when(serverController.getCurrentState()).thenReturn(state);
            final DamageEvent damage = damage(alive);

            listener.onDamage(damage);

            verify(damage).setCancelled(true);
        }
    }

    @Test
    @DisplayName("in a match the living can be hurt and the dead can't")
    void onlyTheLivingAreHurt() {
        final DamageEvent toAlive = damage(alive);
        final DamageEvent toDead = damage(dead);

        listener.onDamage(toAlive);
        listener.onDamage(toDead);

        verify(toAlive, never()).setCancelled(anyBoolean());
        verify(toDead).setCancelled(true);
    }

    @Test
    @DisplayName("the dead can't be targeted, and count as anyone's target in a team game")
    void theDeadArentTargets() {
        final EntityCanHurtEntityEvent atDead = mock(EntityCanHurtEntityEvent.class);
        when(atDead.getDamagee()).thenReturn(dead);
        final EntityCanHurtEntityEvent atAlive = mock(EntityCanHurtEntityEvent.class);
        when(atAlive.getDamagee()).thenReturn(alive);
        final GetEntityRelationshipEvent relation = mock(GetEntityRelationshipEvent.class);
        when(relation.getTarget()).thenReturn(dead);
        when(relation.getEntity()).thenReturn(alive);

        listener.onTarget(atDead);
        listener.onTarget(atAlive);
        listener.onRelation(relation);

        verify(atDead).setResult(Event.Result.DENY);
        verify(atAlive, never()).setResult(any());
        verify(relation).setEntityProperty(EntityProperty.ALL);
    }

    @Test
    @DisplayName("an area skill only reaches the living")
    @SuppressWarnings("unchecked")
    void areaSkillsSkipTheDead() {
        final LivingEntity zombie = mock(LivingEntity.class);
        final List<KeyValue<LivingEntity, EntityProperty>> nearby = new ArrayList<>(List.of(
                new KeyValue<>(alive, EntityProperty.ENEMY),
                new KeyValue<>(dead, EntityProperty.ENEMY),
                new KeyValue<>(zombie, EntityProperty.ENEMY)));
        final FetchNearbyEntityEvent<LivingEntity> event = mock(FetchNearbyEntityEvent.class);
        when(event.getEntities()).thenReturn(nearby);

        listener.onFetchNearby(event);

        assertEquals(List.of(alive, zombie), nearby.stream().map(KeyValue::get).toList());
    }

    @Test
    @DisplayName("a death that leaves one side standing ends the match")
    void aDecidingDeathEndsTheMatch() {
        when(game.attemptGracefulEnding()).thenReturn(true);

        listener.onPlayerDeath(death(dead));

        verify(serverController).transitionTo(GameState.ENDING);
    }

    @Test
    @DisplayName("a death that leaves the match undecided, or one outside a match, ends nothing")
    void otherDeathsEndNothing() {
        when(game.attemptGracefulEnding()).thenReturn(false);
        listener.onPlayerDeath(death(dead));
        listener.onParticipantDeath(new ParticipantDeathEvent(dead, playerController.getParticipant(dead)));

        when(game.attemptGracefulEnding()).thenReturn(true);
        when(serverController.getCurrentState()).thenReturn(GameState.WAITING);
        listener.onPlayerDeath(death(dead));
        listener.onParticipantDeath(new ParticipantDeathEvent(dead, playerController.getParticipant(dead)));

        verify(serverController, never()).transitionTo(any());
    }

    @Test
    @DisplayName("a participant marked dead after their death event is checked for the win again")
    void aMarkedDeathIsChecked() {
        when(game.attemptGracefulEnding()).thenReturn(true);

        listener.onParticipantDeath(new ParticipantDeathEvent(dead, playerController.getParticipant(dead)));

        verify(serverController).transitionTo(GameState.ENDING);
    }

    private PlayerMock participant(boolean isAlive) {
        final PlayerMock player = server.addPlayer();
        final Participant participant = mock(Participant.class);
        when(participant.isAlive()).thenReturn(isAlive);
        when(playerController.getParticipant(player)).thenReturn(participant);
        return player;
    }

    private static DamageEvent damage(PlayerMock damagee) {
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getDamagee()).thenReturn(damagee);
        return event;
    }

    private static CustomDeathEvent death(PlayerMock killed) {
        final CustomDeathEvent event = mock(CustomDeathEvent.class);
        when(event.getKilled()).thenReturn(killed);
        return event;
    }

}
