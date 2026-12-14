package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Riposte")
class RiposteTest {

    private static final double HIT = 6.0;

    private final RunningSkills running = mock(RunningSkills.class);
    private ServerMock server;
    private Knight knight;
    private ActorStateStore state;
    private Riposte skill;
    private RiposteInteraction riposte;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        knight = new Knight(server);
        server.addPlayer(knight);
        skill = riposte(1.0);
        state = InteractionRuns.state();
        riposte = new RiposteInteraction(skill, InteractionRuns.levels(1), mock(SkillCosts.class),
                mock(ChannelInterrupts.class), mock(ClientManager.class, RETURNS_DEEP_STUBS), running, state);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a 1.5 second duration gives a 1500 ms window")
    void aFractionalDurationKeepsItsMilliseconds() {
        assertEquals(1500L, riposte(1.5).getWindowMillis(1));
    }

    @Test
    @DisplayName("raising the sword opens the window, and holding it up past the window fails")
    void theWindowCloses() {
        final InteractionContext channel = new InteractionContext();
        knight.raised = true;

        assertInstanceOf(InteractionResult.Running.class, riposte.tick(knight, 1, channel));
        assertTrue(channel.has(RiposteInteraction.RAISED_AT));
        assertInstanceOf(InteractionResult.Running.class, riposte.tick(knight, 1, channel));

        channel.set(RiposteInteraction.RAISED_AT, System.currentTimeMillis() - 1100);
        assertSame(InteractionResult.Success.ADVANCE, riposte.tick(knight, 1, channel));
    }

    @Test
    @DisplayName("each use opens a window of its own, so an old raise can't fail a new one")
    void eachUseHasItsOwnWindow() {
        final InteractionContext first = new InteractionContext();
        knight.raised = true;
        riposte.tick(knight, 1, first);
        first.set(RiposteInteraction.RAISED_AT, System.currentTimeMillis() - 5000);

        final InteractionContext second = new InteractionContext();
        assertInstanceOf(InteractionResult.Running.class, riposte.tick(knight, 1, second));
        assertInstanceOf(InteractionResult.Running.class, riposte.tick(knight, 1, second));
    }

    @Test
    @DisplayName("lowering the sword after raising it fails")
    void loweringFails() {
        final InteractionContext channel = new InteractionContext();
        knight.raised = true;
        riposte.tick(knight, 1, channel);

        knight.raised = false;
        assertSame(InteractionResult.Success.ADVANCE, riposte.tick(knight, 1, channel));
    }

    @Test
    @DisplayName("a melee hit taken with the sword up is parried, ends the channel and boosts the next melee hit")
    void parryAndBoost() {
        final InteractionContext channel = new InteractionContext();
        channel.set(RiposteInteraction.LEVEL, 1);
        when(running.context(knight, skill)).thenReturn(Optional.of(channel));
        knight.raised = true;
        final PlayerMock attacker = server.addPlayer();

        final InteractionContext hit = new InteractionContext();
        final DamageEvent taken = melee(knight, attacker);
        hit.set(InputMeta.DAMAGE_EVENT, taken);
        riposte.parry(knight, hit);

        assertEquals(0.0, taken.getModifiedDamage(), 1e-9);
        assertSame(InteractionResult.Success.ADVANCE, riposte.tick(knight, 1, channel), "a parry ends the channel");

        final DamageEvent dealt = melee(attacker, knight);
        riposte.boost(knight, dealt);
        assertEquals(HIT + skill.getBonusDamage(1), dealt.getModifiedDamage(), 1e-9);

        final DamageEvent next = melee(attacker, knight);
        riposte.boost(knight, next);
        assertEquals(HIT, next.getModifiedDamage(), 1e-9, "the boost is spent");
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }

    private static Riposte riposte(double duration) {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("skills.knight.riposte.baseDuration", duration);
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        final Riposte skill = new Riposte(champions, mock(ChampionsManager.class));
        skill.loadConfig();
        return skill;
    }

    /** A knight whose sword is up when the test says so. */
    private static final class Knight extends PlayerMock {

        private boolean raised;

        Knight(ServerMock server) {
            super(server, "Knight");
        }

        @Override
        public boolean isHandRaised() {
            return raised;
        }
    }
}
