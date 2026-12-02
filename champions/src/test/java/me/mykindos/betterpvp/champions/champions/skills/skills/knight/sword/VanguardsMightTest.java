package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Vanguard's Might: while the knight holds their block, hits taken are cut by 70% and charge the skill. Letting go
 * turns the charge into Strength I, lasting the charge times the level's maximum duration. Letting go with nothing
 * absorbed gives nothing.
 */
@DisplayName("Vanguard's Might")
class VanguardsMightTest {

    private static final int LEVEL = 2;

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private BlockingPlayer knight;
    private PlayerMock attacker;
    private VanguardsMight vanguard;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The strength effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        when(manager.getClientManager()).thenReturn(mock(ClientManager.class, RETURNS_DEEP_STUBS));
        knight = new BlockingPlayer(server);
        server.addPlayer(knight);
        attacker = server.addPlayer();
        final Champions champions = mock(Champions.class);
        when(champions.isEnabled()).thenReturn(true);
        when(champions.getName()).thenReturn("Champions");
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        vanguard = new VanguardsMight(champions, manager) {
            @Override
            protected int getLevel(Player player) {
                return LEVEL;
            }
        };
        vanguard.loadConfig();
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a hit taken while blocking is cut by 70% and doesn't knock the knight back")
    void blockingCutsTheHit() {
        startBlocking();

        final DamageEvent hit = hit(10.0);
        vanguard.onDamageTaken(hit);

        assertEquals(3.0, hit.getModifiedDamage(), 1e-9);
        assertFalse(hit.isKnockback());
        assertTrue(vanguard.shouldShowShield(knight));
    }

    @Test
    @DisplayName("a hit before the block is raised is taken in full")
    void notBlockingTakesItAll() {
        vanguard.activate(knight, LEVEL);

        final DamageEvent hit = hit(10.0);
        vanguard.onDamageTaken(hit);

        assertEquals(10.0, hit.getModifiedDamage(), 1e-9);
        assertTrue(hit.isKnockback());
    }

    @Test
    @DisplayName("letting go after absorbing 10 damage gives Strength I for a fifth of the level's 5.5 seconds")
    void absorbedDamageBecomesStrength() {
        startBlocking();
        vanguard.onDamageTaken(hit(10.0));

        knight.raised = false;
        vanguard.onUpdate();
        assertTrue(vanguard.isUsingSkill(knight), "Still passing the charge on");
        server.getScheduler().performTicks(20);
        vanguard.updateActionBars();

        // 2% charge per point of damage, so 20%, of 3 seconds and 2.5 more per level: 1.1 seconds
        verify(effects).addEffect(eq(knight), eq(knight), any(), eq("Vanguards Might"), eq(1), eq(1100L), eq(false));
        assertTrue(vanguard.isUsingSkill(knight), "Strength is still running");
    }

    @Test
    @DisplayName("letting go with nothing absorbed gives no Strength and ends the skill")
    void nothingAbsorbedGivesNothing() {
        startBlocking();

        knight.raised = false;
        vanguard.onUpdate();
        vanguard.updateActionBars();

        verify(effects, never()).addEffect(any(), any(), any(), anyString(), anyInt(), anyLong(), anyBoolean());
        assertFalse(vanguard.isUsingSkill(knight));
    }

    @Test
    @DisplayName("cancelling while blocking ends it with nothing absorbed")
    void cancellingGivesNothing() {
        startBlocking();
        vanguard.onDamageTaken(hit(10.0));

        vanguard.onCancel(knight);
        vanguard.updateActionBars();

        verify(effects, never()).addEffect(any(), any(), any(), anyString(), anyInt(), anyLong(), anyBoolean());
        assertFalse(vanguard.shouldShowShield(knight));
    }

    private void startBlocking() {
        vanguard.activate(knight, LEVEL);
        knight.raised = true;
        vanguard.onUpdate();
    }

    private DamageEvent hit(double damage) {
        return new DamageEvent(knight, attacker, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), damage, "Melee");
    }

    /** A player whose raised hand the test controls. */
    private static final class BlockingPlayer extends PlayerMock {

        private boolean raised;

        BlockingPlayer(ServerMock server) {
            super(server, "Knight");
        }

        @Override
        public boolean isHandRaised() {
            return raised;
        }
    }
}
