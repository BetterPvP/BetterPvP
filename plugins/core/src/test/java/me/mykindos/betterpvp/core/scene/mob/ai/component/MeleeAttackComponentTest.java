package me.mykindos.betterpvp.core.scene.mob.ai.component;

import dev.brauw.golem.api.PlayingAnimation;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptDispatcher;
import me.mykindos.betterpvp.core.scene.behavior.ModelScriptHandler;
import me.mykindos.betterpvp.core.scene.mob.MobFixture;
import me.mykindos.betterpvp.core.scene.mob.MobFixture.TestMob;
import me.mykindos.betterpvp.core.scene.mob.animation.MobAnimation;
import me.mykindos.betterpvp.core.scene.mob.sound.MobSound;
import me.mykindos.betterpvp.core.scene.mob.sound.SoundProvider;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeleeAttackComponentTest {

    private final MobFixture fixture = new MobFixture();
    private final SoundProvider attackSound = mock(SoundProvider.class);
    private final TestMob mob = fixture.spawn("knight", created -> {
        created.setAnimation(MobAnimation.IDLE, "idle");
        created.setAnimation(MobAnimation.WALK, "walk");
        created.setAnimation(MobAnimation.ATTACK, "attack");
        created.sound(MobSound.ATTACK, attackSound);
    });
    private final List<List<?>> hits = new ArrayList<>();
    private final MockedConstruction<DamageEvent> damageEvents =
            mockConstruction(DamageEvent.class, (event, context) -> hits.add(context.arguments()));
    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private final LivingEntity target = fixture.living(near());

    @AfterEach
    void close() {
        damageEvents.close();
        fixture.close();
    }

    /** Inside the mob's box grown by 2.5. */
    private Location near() {
        return fixture.at(3.0, 64, 0.5);
    }

    /** Just outside the mob's box grown by 2.5. */
    private Location far() {
        return fixture.at(5.0, 64, 0.5);
    }

    private MeleeAttackComponent melee() {
        final MeleeAttackComponent melee = new MeleeAttackComponent(mob, fixture.clock(), () -> null, processor);
        mob.setCurrentTarget(target);
        return melee;
    }

    @Test
    void ac16_runsWhileTheMobHasAValidTarget() {
        final MeleeAttackComponent melee = new MeleeAttackComponent(mob, fixture.clock(), () -> null, processor);
        assertFalse(melee.canStart());

        mob.setCurrentTarget(target);
        assertTrue(melee.canStart());
        assertTrue(melee.shouldContinue());

        when(target.isDead()).thenReturn(true);
        assertFalse(melee.shouldContinue());
    }

    @Test
    void ac16_chasesATargetOutOfReach() {
        final MeleeAttackComponent melee = melee();
        fixture.move(target, far());

        melee.tick();

        verify(fixture.pathfinder).moveTo(far(), 1.0);
        verify(fixture.animations).play(Clips.of("walk", 0.2, 0.2, 1.0, false));
        assertTrue(hits.isEmpty());
    }

    @Test
    void ac16_swingsWithinReachPlayingAttackAndTheAttackSound() {
        final MeleeAttackComponent melee = melee();

        melee.tick();

        assertEquals(1, hits.size());
        assertEquals(target, hits.getFirst().get(0));
        assertEquals(fixture.body, hits.getFirst().get(1));
        assertEquals(4.0, hits.getFirst().get(hits.getFirst().size() - 1));
        verify(processor).processDamageEvent(damageEvents.constructed().getFirst());
        verify(fixture.animations).play(Clips.of("attack", 0.2, 0.2, 1.0, true));
        verify(attackSound).resolve(mob);
        verify(fixture.pathfinder, never()).moveTo(any(Location.class), anyDouble());
    }

    @Test
    void ac16_swingsOnItsCooldown() {
        final MeleeAttackComponent melee = melee();

        melee.tick();
        melee.tick();
        fixture.advance(399);
        melee.tick();
        assertEquals(1, hits.size());

        fixture.advance(1);
        melee.tick();
        assertEquals(2, hits.size());
    }

    @Test
    void ac16_staysRootedForTheCooldownAfterASwing() {
        final MeleeAttackComponent melee = melee();
        melee.tick();
        fixture.move(target, far());

        fixture.advance(100);
        melee.tick();
        verify(fixture.pathfinder, never()).moveTo(any(Location.class), anyDouble());
        verify(fixture.pathfinder).stopPathfinding();

        fixture.advance(300);
        melee.tick();
        verify(fixture.pathfinder).moveTo(far(), 1.0);
    }

    @Test
    void ac16_aSetFreezeTimeReplacesTheCooldown() {
        final MeleeAttackComponent melee = melee().freezeMillis(1000L).cooldownMillis(200);
        melee.tick();
        fixture.move(target, far());

        fixture.advance(500);
        melee.tick();
        verify(fixture.pathfinder, never()).moveTo(any(Location.class), anyDouble());

        fixture.advance(500);
        melee.tick();
        verify(fixture.pathfinder).moveTo(far(), 1.0);
    }

    @Test
    void ac16_aFreezeOfZeroTurnsRootingOff() {
        final MeleeAttackComponent melee = melee().freezeMillis(0L);
        melee.tick();
        fixture.move(target, far());

        fixture.advance(100);
        melee.tick();

        verify(fixture.pathfinder).moveTo(far(), 1.0);
    }

    @Test
    void ac16_aWindUpDelaysTheHit() {
        final MeleeAttackComponent melee = melee().windupMillis(200);

        melee.tick();
        verify(fixture.animations).play(Clips.of("attack", 0.2, 0.2, 1.0, true));
        assertTrue(hits.isEmpty());
        fixture.advance(199);
        melee.tick();
        assertTrue(hits.isEmpty());

        fixture.advance(1);
        melee.tick();
        assertEquals(1, hits.size());
    }

    @Test
    void aHitOnAKeyframeWaitsForTheModelToReachIt() {
        final ModelScriptDispatcher dispatcher = mock(ModelScriptDispatcher.class);
        final MeleeAttackComponent melee = new MeleeAttackComponent(mob, fixture.clock(), () -> dispatcher, processor)
                .strikeKeyframe("hit");
        mob.setCurrentTarget(target);
        melee.start();
        final ArgumentCaptor<ModelScriptHandler> handler = ArgumentCaptor.forClass(ModelScriptHandler.class);
        verify(dispatcher).register(handler.capture());
        assertEquals(fixture.model, handler.getValue().getModel());
        final PlayingAnimation swing = mock(PlayingAnimation.class);

        handler.getValue().onScript(swing, "hit");
        assertTrue(hits.isEmpty(), "no swing yet");
        melee.tick();
        handler.getValue().onScript(swing, "step");
        assertTrue(hits.isEmpty(), "another keyframe");
        handler.getValue().onScript(swing, "hit");
        handler.getValue().onScript(swing, "hit");
        assertEquals(1, hits.size());

        melee.stop();
        verify(dispatcher).unregister(handler.getValue());
    }

    @Test
    void ac16_aDelayedHitMissesATargetThatDied() {
        final MeleeAttackComponent melee = melee().windupMillis(200);
        melee.tick();

        when(target.isDead()).thenReturn(true);
        fixture.advance(200);
        melee.tick();

        assertTrue(hits.isEmpty());
    }

    @Test
    void ac16_aDelayedHitMissesATargetThatLeftReach() {
        final MeleeAttackComponent melee = melee().windupMillis(200);
        melee.tick();

        fixture.move(target, far());
        fixture.advance(200);
        melee.tick();

        assertTrue(hits.isEmpty());
    }

    @Test
    void ac16_stoppingDropsThePendingHitAndPlaysIdle() {
        final MeleeAttackComponent melee = melee().windupMillis(200).cooldownMillis(10_000).freezeMillis(0L);
        melee.tick();

        melee.stop();
        fixture.advance(300);
        melee.tick();

        assertTrue(hits.isEmpty());
        verify(fixture.pathfinder, times(1)).stopPathfinding();
        verify(fixture.animations).play(Clips.of("idle", 0.2, 0.2, 1.0, false));
    }

    @Test
    void ac16_theDamageCanBeChanged() {
        melee().damage(9).tick();

        assertEquals(9.0, hits.getFirst().get(hits.getFirst().size() - 1));
    }
}
