package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.CustomKnockbackEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Excessive Force: for a few seconds the assassin's melee hits knock back again, at three quarters strength. The
 * cooldown only starts once it ends, so the shipped cooldown is counted from the end of the duration.
 */
@DisplayName("Excessive Force")
class ExcessiveForceTest {

    private static final int LEVEL = 2;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private ExtendedYamlConfiguration config;
    private ServerMock server;
    private PlayerMock assassin;
    private PlayerMock target;
    private ActorStateStore state;
    private ExcessiveForce force;
    private ExcessiveForceInteraction interaction;

    @BeforeEach
    void setUp() throws IOException, InvalidConfigurationException {
        server = MockBukkit.mock();
        assassin = server.addPlayer();
        target = server.addPlayer();
        config = shippedConfig();
        state = InteractionRuns.state();
        force = force();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("lasts 2.5 seconds and half a second more each level, at 75% knockback, with the shipped settings")
    void shippedNumbers() {
        assertEquals(2.5, force.getDuration(1));
        assertEquals(3.0, force.getDuration(2));
        assertEquals(0.75, force.getKnockbackPercent(1));
        assertEquals(0.75, force.getKnockbackPercent(3));
    }

    @Test
    @DisplayName("the cooldown is 18 seconds less 2 a level, counted from when the duration ends")
    void cooldownExcludesTheDuration() {
        assertEquals(18.0 - 2.5, force.getCooldown(1));
        assertEquals(16.0 - 3.0, force.getCooldown(2));
        assertEquals(14.0 - 3.5, force.getCooldown(3));
    }

    @Test
    @DisplayName("while active, a melee hit knocks back again at 75% strength")
    void activeHitsKnockBack() {
        use();

        final DamageEvent hit = melee();
        hit.setKnockback(false);
        interaction.setKnockback(assassin, hit);
        final CustomKnockbackEvent knockback = new CustomKnockbackEvent(target, assassin, 4.0, hit);
        interaction.onKnockback(knockback);

        assertTrue(hit.isKnockback());
        assertEquals(0.75, knockback.getMultiplier(), 1e-9);
    }

    @Test
    @DisplayName("before it is used, hits keep the assassin's usual no-knockback")
    void inactiveHitsDont() {
        final DamageEvent hit = melee();
        hit.setKnockback(false);
        interaction.setKnockback(assassin, hit);
        final CustomKnockbackEvent knockback = new CustomKnockbackEvent(target, assassin, 4.0, hit);
        interaction.onKnockback(knockback);

        assertFalse(hit.isKnockback());
        assertEquals(1.0, knockback.getMultiplier(), 1e-9);
    }

    @Test
    @DisplayName("when it runs out, the level's cooldown starts")
    @SuppressWarnings("unchecked")
    void runningOutStartsTheCooldown() throws InterruptedException {
        config.set("skills.assassin.excessiveforce.baseDuration", 0.0);
        config.set("skills.assassin.excessiveforce.durationPerLevel", 0.0);
        force = force();
        use();

        Thread.sleep(2);
        interaction.expire(assassin, LEVEL);

        verify(cooldowns).removeCooldown(assassin, "Excessive Force", true);
        verify(cooldowns).use(eq(assassin), eq("Excessive Force"), eq(16.0), anyBoolean(), eq(true), anyBoolean(),
                any(Predicate.class));
        final DamageEvent hit = melee();
        hit.setKnockback(false);
        interaction.setKnockback(assassin, hit);
        assertFalse(hit.isKnockback());
    }

    @Test
    @DisplayName("an assassin who unequips it or changes class loses it without starting the cooldown")
    @SuppressWarnings("unchecked")
    void unequippingEndsIt() {
        use();
        force.invalidatePlayer(assassin, mock(Gamer.class, Answers.RETURNS_DEEP_STUBS));

        interaction.expire(assassin, LEVEL);

        verify(cooldowns, never()).use(any(Player.class), anyString(), anyDouble(), anyBoolean(), anyBoolean(),
                anyBoolean(), any(Predicate.class));
        final DamageEvent hit = melee();
        hit.setKnockback(false);
        interaction.setKnockback(assassin, hit);
        assertFalse(hit.isKnockback());
    }

    private void use() {
        interaction.start(assassin, LEVEL, new InteractionContext());
    }

    private ExcessiveForce force() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final ExcessiveForce skill = new ExcessiveForce(champions, manager, state);
        skill.loadConfig();
        interaction = new ExcessiveForceInteraction(skill, InteractionRuns.levels(LEVEL), mock(SkillCosts.class), state,
                cooldowns);
        return skill;
    }

    private DamageEvent melee() {
        return new DamageEvent(target, assassin, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
    }

    private static ExtendedYamlConfiguration shippedConfig() throws IOException, InvalidConfigurationException {
        final ExtendedYamlConfiguration shipped = new ExtendedYamlConfiguration();
        try (InputStream in = ExcessiveForceTest.class.getClassLoader()
                .getResourceAsStream("configs/skills/skills.yml")) {
            shipped.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        return shipped;
    }
}
