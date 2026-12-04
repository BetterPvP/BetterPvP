package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageTests;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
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
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
 * quarter second more each level, and deals no damage.
 */
@DisplayName("Blizzard")
class BlizzardTest {

    private final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
    private final EnergyService energy = mock(EnergyService.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final SkillLevelService levels = InteractionRuns.levels(2);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private RaisingPlayer mage;
    private PlayerMock target;
    private Blizzard blizzard;
    private SkillProjectiles projectiles;
    private BlizzardInteraction interaction;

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
        when(energy.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        blizzard = new Blizzard(champions, manager) {
            @Override
            public boolean isHolding(org.bukkit.entity.Player player) {
                return true;
            }
        };
        blizzard.loadConfig();
        projectiles = MageTests.projectiles(levels);
        interaction = new BlizzardInteraction(blizzard, levels, mock(SkillCosts.class), mock(ChannelInterrupts.class),
                energy, effects, projectiles);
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
        assertEquals(3, blizzard.getSlowStrength());
    }

    @Test
    @DisplayName("starting costs 20 energy, and without it nothing starts")
    void startCost() {
        assertInstanceOf(InteractionResult.Running.class, start(mage));
        verify(energy).use(mage, "Blizzard", 20.0, true);

        final PlayerMock broke = server.addPlayer();
        when(energy.use(eq(broke), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
        assertInstanceOf(InteractionResult.Fail.class, start(broke));
    }

    @Test
    @DisplayName("while right click is held it throws a snowball every tick, for energy each one")
    void throwsWhileHeld() {
        final InteractionContext context = new InteractionContext();
        interaction.fire(mage, 2, context, mage.getLocation().getDirection(), UnaryOperator.identity());

        assertInstanceOf(InteractionResult.Running.class, interaction.tick(mage, 2, context));
        assertInstanceOf(InteractionResult.Running.class, interaction.tick(mage, 2, context));

        assertEquals(2, mage.thrown.size());
        assertEquals(2, projectiles.of(mage, blizzard).size());
        verify(energy, times(2)).use(mage, "Blizzard", blizzard.getEnergy(mage, 2) / 20, true);
    }

    @Test
    @DisplayName("letting go of right click, or running out of energy, stops it")
    void stops() {
        final InteractionContext context = new InteractionContext();
        interaction.fire(mage, 2, context, mage.getLocation().getDirection(), UnaryOperator.identity());
        mage.raised = false;
        assertEquals(InteractionResult.Success.ADVANCE, interaction.tick(mage, 2, context));

        mage.raised = true;
        when(energy.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(false);
        assertEquals(InteractionResult.Success.ADVANCE, interaction.tick(mage, 2, context));

        assertTrue(mage.thrown.isEmpty());
    }

    @Test
    @DisplayName("a snowball that hits slows the target for 2.25 seconds at level 2 and deals no damage, once")
    void snowballSlows() {
        final InteractionContext context = new InteractionContext();
        interaction.fire(mage, 2, context, mage.getLocation().getDirection(), UnaryOperator.identity());
        interaction.tick(mage, 2, context);
        final Snowball snowball = mage.thrown.getFirst();

        final DamageEvent hit = hitBy(snowball);
        runHit(hit);

        verify(effects).addEffect(target, mage, EffectTypes.SLOWNESS, 3, 2250L);
        assertTrue(hit.isCancelled());
        assertFalse(snowball.isValid(), "the snowball is spent");
    }

    @Test
    @DisplayName("with Multishot each tick throws several snowballs, which slow a target once between them")
    void multishot() {
        final InteractionContext context = new InteractionContext();
        interaction.fire(mage, 2, context, mage.getLocation().getDirection(),
                modifiers -> modifiers.withCount(3).withSpread(10).withSharedHits());
        interaction.tick(mage, 2, context);
        assertEquals(3, mage.thrown.size());

        runHit(hitBy(mage.thrown.get(0)));
        final DamageEvent second = hitBy(mage.thrown.get(1));
        runHit(second);

        verify(effects, times(1)).addEffect(eq(target), eq(mage), eq(EffectTypes.SLOWNESS), anyInt(), anyLong());
        assertTrue(second.isCancelled(), "the second snowball still deals no damage");
    }

    @Test
    @DisplayName("with Pierce a snowball goes on past the target it hit")
    void pierce() {
        final List<BlizzardInteraction.Flake> launched = new ArrayList<>();
        launched.add(interaction.launch(mage, 2, mage.getLocation().getDirection(),
                ProjectileModifiers.SINGLE.withPierces(1)));

        runHit(hitBy(launched.getFirst().getSnowball()));

        assertEquals(1, projectiles.<BlizzardInteraction.Flake>of(mage, blizzard).stream()
                .filter(flake -> flake.getSnowball().isValid()).count(), "a snowball flies on");
    }

    @Test
    @DisplayName("any other snowball is left alone")
    void otherSnowballs() {
        final Snowball snowball = mage.launchProjectile(Snowball.class);
        mage.thrown.clear();

        final DamageEvent hit = hitBy(snowball);
        runHit(hit);

        verify(effects, never()).addEffect(any(LivingEntity.class), any(LivingEntity.class), any(), anyInt(), anyLong());
        assertFalse(hit.isCancelled());
    }

    private InteractionResult start(PlayerMock player) {
        return interaction.fire(player, 2, new InteractionContext(), player.getLocation().getDirection(),
                UnaryOperator.identity());
    }

    private void runHit(DamageEvent hit) {
        final InteractionContext context = new InteractionContext();
        // The damage event is execution data, which starting an execution clears, so it goes in after the start
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        context.set(InputMeta.DAMAGE_EVENT, hit);
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.getEntity()).thenReturn(mage);
        interaction.getBackground().getFirst().execute(actor, context, null, null);
    }

    private DamageEvent hitBy(Snowball snowball) {
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(snowball);
        return new DamageEvent(target, mage, snowball, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 0.0);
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
