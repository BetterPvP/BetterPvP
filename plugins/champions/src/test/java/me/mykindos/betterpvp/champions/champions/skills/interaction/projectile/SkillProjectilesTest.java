package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Skill projectiles in flight")
class SkillProjectilesTest {

    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final Skill skill = mock(Skill.class);
    private final Skill other = mock(Skill.class);
    private SkillProjectiles projectiles;
    private PlayerMock caster;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        caster = server.addPlayer();
        projectiles = new SkillProjectiles(levels);
        when(levels.getEffectiveLevel(any(), any())).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a projectile moves each tick until it is finished, then finishes once")
    void ticksUntilFinished() {
        final SkillProjectile projectile = mock(SkillProjectile.class);
        projectiles.track(caster, skill, projectile);

        projectiles.tick();
        projectiles.tick();
        when(projectile.isFinished()).thenReturn(true);
        projectiles.tick();
        projectiles.tick();

        verify(projectile, times(2)).tick();
        verify(projectile, times(1)).finish();
        assertTrue(projectiles.of(caster, skill).isEmpty());
    }

    @Test
    @DisplayName("a projectile finishes once its caster no longer has the skill")
    void finishesWithoutSkill() {
        final SkillProjectile projectile = mock(SkillProjectile.class);
        projectiles.track(caster, skill, projectile);
        when(levels.getEffectiveLevel(caster, skill)).thenReturn(0);

        projectiles.tick();

        verify(projectile, never()).tick();
        verify(projectile).finish();
    }

    @Test
    @DisplayName("projectiles are listed and discarded per skill, and all go when the caster quits")
    void perSkillAndQuit() {
        final SkillProjectile first = mock(SkillProjectile.class);
        final SkillProjectile second = mock(SkillProjectile.class);
        final SkillProjectile elsewhere = mock(SkillProjectile.class);
        projectiles.track(caster, skill, first);
        projectiles.track(caster, skill, second);
        projectiles.track(caster, other, elsewhere);

        assertEquals(List.of(first, second), projectiles.of(caster, skill));

        projectiles.discard(caster, skill);
        verify(first).discard();
        verify(second).discard();
        verify(elsewhere, never()).discard();
        assertEquals(List.of(elsewhere), projectiles.of(caster, other));

        projectiles.onQuit(new PlayerQuitEvent(caster, net.kyori.adventure.text.Component.empty(),
                PlayerQuitEvent.QuitReason.DISCONNECTED));
        verify(elsewhere).discard();
        verify(elsewhere, never()).finish();
        assertTrue(projectiles.of(caster, other).isEmpty());
        verify(levels, never()).getEffectiveLevel(eq(caster), eq(skill));
    }
}
