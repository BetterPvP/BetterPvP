package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bloodthirst (CLANS-299): any damage the assassin deals takes Slash's per-hit reduction off its cooldown, not only
 * melee hits and Slash's own; damage over time doesn't.
 */
@DisplayName("Bloodthirst")
class BloodthirstInteractionTest {

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private ServerMock server;
    private PlayerMock assassin;
    private PlayerMock target;
    private Slash slash;
    private SlashInteraction interaction;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        assassin = server.addPlayer();
        target = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        slash = new Slash(champions, manager);
        slash.loadConfig();
        interaction = AssassinSwordInteractions.slash(slash, InteractionRuns.levels(1), mock(SkillCosts.class),
                cooldowns);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an arrow takes time off Slash's cooldown with Bloodthirst, and not without it")
    void arrowsCount() {
        final DamageEvent arrow = hit(EntityDamageEvent.DamageCause.PROJECTILE, "Arrow");

        interaction.rehone(assassin, 1, arrow);
        verify(cooldowns, never()).reduceCooldown(any(), anyString(), anyDouble());

        interaction.rehone(assassin, 1, arrow, BloodthirstInteraction::counts);
        verify(cooldowns).reduceCooldown(assassin, "Slash", slash.getCooldownDecrease(1));
    }

    @Test
    @DisplayName("melee, arrows and skills count; poison, wither, fire and bleed don't")
    void whatCounts() {
        assertTrue(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.ENTITY_ATTACK, "Melee")));
        assertTrue(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.PROJECTILE, "Arrow")));
        assertTrue(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.CUSTOM, "Slash")));
        assertFalse(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.POISON, "Poison")));
        assertFalse(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.WITHER, "Wither")));
        assertFalse(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.FIRE_TICK, "Fire")));
        assertFalse(BloodthirstInteraction.counts(hit(EntityDamageEvent.DamageCause.CUSTOM, "Bleed")));
    }

    @Test
    @DisplayName("replaces Slash's background with its own, keeping Slash's dash")
    void replacesTheBackground() {
        final BloodthirstInteraction bloodthirst = new BloodthirstInteraction(interaction);
        assertEquals(1, bloodthirst.getBackground().size());
        assertNotSame(interaction.getBackground().getFirst(), bloodthirst.getBackground().getFirst());
        assertEquals(interaction, bloodthirst.getBase());
    }

    private DamageEvent hit(EntityDamageEvent.DamageCause cause, String reason) {
        return new DamageEvent(target, assassin, null, new VanillaDamageCause(cause), 4.0, reason);
    }
}
