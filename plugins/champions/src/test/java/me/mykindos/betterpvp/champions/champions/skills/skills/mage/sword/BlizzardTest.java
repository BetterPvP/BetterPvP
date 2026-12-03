package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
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

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Blizzard: after 20 energy up front, holding right click throws a snowball every tick for a little energy each,
 * pushing the mage back. A snowball that hits pushes its target and slows them, for 2 seconds at level 1 and a
 * quarter second more each level.
 */
@DisplayName("Blizzard")
class BlizzardTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private RaisingPlayer mage;
    private PlayerMock target;
    private Blizzard blizzard;

    @BeforeEach
    void setUp() {
        // The stat lookup is a real one with no modifiers, not a deep stub that would turn every stat into 0
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        // The slowness effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        mage = new RaisingPlayer(server);
        server.addPlayer(mage);
        mage.teleport(new Location(mage.getWorld(), 0, 64, 0));
        target = server.addPlayer();
        when(manager.getEnergy().use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        blizzard = blizzard(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("slows with slowness III for 2 seconds at level 1 and a quarter second more each level")
    void defaultNumbers() {
        assertEquals(2.0, blizzard.getSlowDuration(1));
        assertEquals(2.25, blizzard.getSlowDuration(2));
        assertEquals(0.3, blizzard.getPushForwardStrength(2));
    }

    @Test
    @DisplayName("starting costs 20 energy, and without it nothing starts")
    void startCost() {
        assertTrue(blizzard.activate(mage, 2));
        verify(manager.getEnergy()).use(mage, "Blizzard", 20.0, true);

        final PlayerMock broke = server.addPlayer();
        when(manager.getEnergy().use(eq(broke), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
        assertFalse(blizzard.activate(broke, 2));
    }

    @Test
    @DisplayName("while right click is held it throws a snowball every tick, for energy each one")
    void throwsWhileHeld() {
        blizzard.activate(mage, 2);

        blizzard.onUpdate();
        blizzard.onUpdate();

        assertEquals(2, snowballs().size());
        verify(manager.getEnergy(), times(2)).use(mage, "Blizzard", blizzard.getEnergy(2) / 20, true);
    }

    @Test
    @DisplayName("letting go of right click, or running out of energy, stops it")
    void stops() {
        blizzard.activate(mage, 2);
        mage.raised = false;
        blizzard.onUpdate();
        mage.raised = true;
        blizzard.onUpdate();

        blizzard.activate(mage, 2);
        when(manager.getEnergy().use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
        blizzard.onUpdate();
        when(manager.getEnergy().use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        blizzard.onUpdate();

        assertTrue(snowballs().isEmpty());
    }

    @Test
    @DisplayName("a snowball that hits slows the target for 2.25 seconds at level 2 and deals no damage, once")
    void snowballSlows() {
        blizzard.activate(mage, 2);
        blizzard.onUpdate();
        final Snowball snowball = snowballs().getFirst();

        final DamageEvent hit = hitBy(snowball);
        blizzard.onHit(hit);

        verify(manager.getEffects()).addEffect(target, mage, EffectTypes.SLOWNESS, 3, 2250L);
        assertTrue(hit.isCancelled());

        final DamageEvent again = hitBy(snowball);
        blizzard.onHit(again);
        assertFalse(again.isCancelled());
    }

    @Test
    @DisplayName("any other snowball is left alone")
    void otherSnowballs() {
        final Snowball snowball = mage.launchProjectile(Snowball.class);
        mage.thrown.clear();

        final DamageEvent hit = hitBy(snowball);
        blizzard.onHit(hit);

        verify(manager.getEffects(), never())
                .addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
        assertFalse(hit.isCancelled());
    }

    private List<Snowball> snowballs() {
        return mage.thrown;
    }

    private DamageEvent hitBy(Snowball snowball) {
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(snowball);
        return new DamageEvent(target, mage, snowball, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 0.0);
    }

    private Blizzard blizzard(int level) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final Blizzard skill = new Blizzard(champions, manager) {
            @Override
            protected int getLevel(Player player) {
                return level;
            }

            @Override
            public boolean isHolding(Player player) {
                return true;
            }

            @Override
            public boolean hasSkill(Player player) {
                return level > 0;
            }
        };
        skill.loadConfig();
        return skill;
    }

    /** MockBukkit can't raise a hand or set a shooter, so this one holds right click until told to let go, and keeps what it throws. */
    private static final class RaisingPlayer extends PlayerMock {

        private final List<Snowball> thrown = new ArrayList<>();
        private boolean raised = true;

        RaisingPlayer(ServerMock server) {
            super(server, "Mage");
        }

        @Override
        public boolean isHandRaised() {
            return raised;
        }

        @Override
        public <T extends Projectile> T launchProjectile(Class<? extends T> projectile) {
            final T launched = super.launchProjectile(projectile);
            // MockBukkit leaves the shooter unset, where a real launch sets it
            launched.setShooter(this);
            if (launched instanceof Snowball snowball) {
                thrown.add(snowball);
            }
            return launched;
        }
    }
}
