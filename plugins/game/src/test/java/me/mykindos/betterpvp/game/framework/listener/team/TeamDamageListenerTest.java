package me.mykindos.betterpvp.game.framework.listener.team;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitEntityEvent;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.model.team.Team;
import me.mykindos.betterpvp.game.framework.model.team.TeamProperties;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import org.bukkit.GameMode;
import org.bukkit.event.Event;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashSet;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Friendly fire in team games: teammates can't hurt each other while a game is on, count as friendly to each other's
 * skills, and aren't hit by each other's throwables unless the throwable says it hits friends.
 */
@DisplayName("Friendly fire")
class TeamDamageListenerTest {

    private final ServerController serverController = mock(ServerController.class);
    private final Domination game = mock(Domination.class);
    private final Team red = new Team(TeamProperties.defaultRed(4), new HashSet<>());
    private final Team blue = new Team(TeamProperties.defaultBlue(4), new HashSet<>());
    private ServerMock server;
    private PlayerMock redOne;
    private PlayerMock redTwo;
    private PlayerMock blueOne;
    private TeamDamageListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        redOne = server.addPlayer();
        redTwo = server.addPlayer();
        blueOne = server.addPlayer();
        when(game.getPlayerTeam(redOne)).thenReturn(red);
        when(game.getPlayerTeam(redTwo)).thenReturn(red);
        when(game.getPlayerTeam(blueOne)).thenReturn(blue);
        doReturn(game).when(serverController).getCurrentGame();
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        listener = new TeamDamageListener(serverController);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("teammates can't hurt each other in a game, but enemies can")
    void teammatesCantHurtEachOther() {
        final DamageEvent friendly = damage(redOne, redTwo);
        final DamageEvent hostile = damage(redOne, blueOne);

        listener.onDamage(friendly);
        listener.onDamage(hostile);

        verify(friendly).setCancelled(true);
        verify(hostile, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("before the game starts, teammates' damage isn't touched")
    void beforeTheGameNothingChanges() {
        when(serverController.getCurrentState()).thenReturn(GameState.WAITING);
        final DamageEvent friendly = damage(redOne, redTwo);

        listener.onDamage(friendly);

        verify(friendly, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("teammates are friendly to each other's skills and can't be targeted")
    void teammatesAreFriendly() {
        final GetEntityRelationshipEvent relation = mock(GetEntityRelationshipEvent.class);
        when(relation.getTarget()).thenReturn(redTwo);
        when(relation.getEntity()).thenReturn(redOne);
        final EntityCanHurtEntityEvent canHurt = mock(EntityCanHurtEntityEvent.class);
        when(canHurt.getDamagee()).thenReturn(redTwo);
        when(canHurt.getDamager()).thenReturn(redOne);
        final EntityCanHurtEntityEvent canHurtEnemy = mock(EntityCanHurtEntityEvent.class);
        when(canHurtEnemy.getDamagee()).thenReturn(blueOne);
        when(canHurtEnemy.getDamager()).thenReturn(redOne);

        listener.onRelation(relation);
        listener.onTarget(canHurt);
        listener.onTarget(canHurtEnemy);

        verify(relation).setEntityProperty(EntityProperty.FRIENDLY);
        verify(canHurt).setResult(Event.Result.DENY);
        verify(canHurtEnemy, never()).setResult(Event.Result.DENY);
    }

    @Test
    @DisplayName("a teammate's throwable passes through, unless it is one that hits friends")
    void throwablesPassThroughTeammates() {
        final ThrowableHitEntityEvent friendly = hit(redOne, redTwo, false);
        final ThrowableHitEntityEvent friendlyHealing = hit(redOne, redTwo, true);
        final ThrowableHitEntityEvent hostile = hit(redOne, blueOne, false);

        listener.onThrowableHitEntity(friendly);
        listener.onThrowableHitEntity(friendlyHealing);
        listener.onThrowableHitEntity(hostile);

        verify(friendly).setCancelled(true);
        verify(friendlyHealing, never()).setCancelled(anyBoolean());
        verify(hostile, never()).setCancelled(anyBoolean());
    }

    @Test
    @DisplayName("nobody's throwable hits a player in creative or spectating")
    void throwablesMissCreativeAndSpectators() {
        blueOne.setGameMode(GameMode.SPECTATOR);
        final ThrowableHitEntityEvent atSpectator = hit(redOne, blueOne, true);

        listener.onThrowableHitEntity(atSpectator);

        verify(atSpectator).setCancelled(true);
    }

    private DamageEvent damage(PlayerMock damager, PlayerMock damagee) {
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getDamagee()).thenReturn(damagee);
        return event;
    }

    private ThrowableHitEntityEvent hit(PlayerMock thrower, PlayerMock target, boolean hitsFriends) {
        final ThrowableItem throwable = mock(ThrowableItem.class);
        when(throwable.getThrower()).thenReturn(thrower);
        when(throwable.isCanHitFriendlies()).thenReturn(hitsFriends);
        final ThrowableHitEntityEvent event = mock(ThrowableHitEntityEvent.class);
        when(event.getThrowable()).thenReturn(throwable);
        when(event.getCollision()).thenReturn(target);
        return event;
    }

}
