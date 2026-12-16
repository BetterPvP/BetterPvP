package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Evade: the channel holds while the sword is up, fails when it is lowered or held past the window, and dodges a melee
 * hit taken meanwhile.
 */
@DisplayName("Evade")
class EvadeTest {

    private final RunningSkills running = mock(RunningSkills.class);
    private ServerMock server;
    private Assassin assassin;
    private Evade skill;
    private EvadeInteraction evade;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        assassin = new Assassin(server);
        server.addPlayer(assassin);
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        skill = new Evade(champions, mock(ChampionsManager.class)) {
            @Override
            public boolean isHolding(Player player) {
                return true;
            }
        };
        skill.loadConfig();
        evade = new EvadeInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ChannelInterrupts.class), running, mock(DamageDelayManager.class), mock(CooldownManager.class),
                mock(TeleportRules.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the channel holds while the sword is up, and lowering it fails")
    void lowering() {
        final InteractionContext channel = new InteractionContext();
        assassin.raised = true;
        assertInstanceOf(InteractionResult.Running.class, evade.start(assassin, 1, channel));
        assertInstanceOf(InteractionResult.Running.class, evade.tick(assassin, 1, channel));

        assassin.raised = false;
        assertSame(InteractionResult.Success.ADVANCE, evade.tick(assassin, 1, channel));
    }

    @Test
    @DisplayName("holding the sword up past the window fails")
    void theWindowCloses() {
        final InteractionContext channel = new InteractionContext();
        assassin.raised = true;
        evade.start(assassin, 1, channel);
        channel.set(EvadeInteraction.RAISED_AT, System.currentTimeMillis() - 1000);

        assertSame(InteractionResult.Success.ADVANCE, evade.tick(assassin, 1, channel));
    }

    @Test
    @DisplayName("a melee hit taken while channelling is dodged, and the assassin's own hits are cancelled")
    void dodges() {
        final InteractionContext channel = new InteractionContext();
        channel.set(EvadeInteraction.LEVEL, 1);
        evade.start(assassin, 1, channel);
        when(running.context(assassin, skill)).thenReturn(Optional.of(channel));
        final PlayerMock attacker = server.addPlayer();

        final DamageEvent taken = new DamageEvent(assassin, attacker, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, "Melee");
        evade.evade(assassin, taken);

        assertTrue(taken.isCancelled());
        assertTrue(evade.channelling(assassin));
    }

    @Test
    @DisplayName("an arrow isn't dodged")
    void arrowsAreNot() {
        final InteractionContext channel = new InteractionContext();
        evade.start(assassin, 1, channel);
        when(running.context(assassin, skill)).thenReturn(Optional.of(channel));

        final DamageEvent arrow = new DamageEvent(assassin, server.addPlayer(), null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 4.0, "Arrow");
        evade.evade(assassin, arrow);

        assertFalse(arrow.isCancelled());
    }

    /** An assassin whose sword is up when the test says so. */
    private static final class Assassin extends PlayerMock {

        private boolean raised;

        Assassin(ServerMock server) {
            super(server, "Assassin");
        }

        @Override
        public boolean isHandRaised() {
            return raised;
        }

        @Override
        public boolean isInBubbleColumn() {
            return false; // MockBukkit doesn't implement it, and Evade ends in liquid
        }
    }
}
