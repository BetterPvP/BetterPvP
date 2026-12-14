package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageOverrides;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.bukkit.plugin.Plugin;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Ball Lightning (CLANS-303): where the crystal holder's orb would burst it hangs for 2 seconds, zapping enemies
 * within 3 blocks every half second for a quarter of the orb's damage, then bursts. Everyone else's orb bursts at
 * once.
 */
@DisplayName("Ball Lightning")
class BallLightningTest {

    private static final double DELTA = 1e-9;

    private final ChampionsManager manager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final DamageEventProcessor damageEvents = mock(DamageEventProcessor.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private MockedStatic<UtilEntity> nearby;
    private Plugin scheduler;
    private PlayerMock mage;
    private PlayerMock enemy;
    private LightningOrb lightningOrb;
    private LightningOrbInteraction base;

    @BeforeEach
    void setUp() {
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        server = MockBukkit.mock();
        scheduler = MockBukkit.createMockPlugin();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        // MockBukkit can't search the world for nearby entities: the enemy is whoever stands within the radius
        nearby = Mockito.mockStatic(UtilEntity.class, Mockito.CALLS_REAL_METHODS);
        nearby.when(() -> UtilEntity.getNearbyEnemies(any(), any(), anyDouble())).thenAnswer(call -> {
            final Location at = call.getArgument(1);
            final double radius = call.getArgument(2);
            return enemy.getLocation().distance(at) <= radius ? List.<LivingEntity>of(enemy) : List.<LivingEntity>of();
        });
        mage = server.addPlayer("Mage");
        mage.teleport(new Location(mage.getWorld(), 0, 64, 0));
        enemy = server.addPlayer("Enemy");
        enemy.teleport(new Location(mage.getWorld(), 0, 64, 10));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        lightningOrb = new LightningOrb(champions, manager);
        lightningOrb.loadConfig();
        base = new LightningOrbInteraction(lightningOrb, levels, mock(SkillCosts.class), mock(EffectManager.class),
                damageEvents, mock(ThrowableHandler.class));
    }

    @AfterEach
    void tearDown() {
        nearby.close();
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the crystal holder's Lightning Orb becomes Ball Lightning: 2 s, every 0.5 s, 3 blocks, 25%")
    void bindingOnlyForTheHolder() {
        final SkillAugment augment = AugmentCatalogue.all().stream()
                .filter(candidate -> candidate.getId().equals("ball-lightning")).findFirst().orElseThrow();
        final Map<UUID, List<SkillAugmentTier>> held = Map.of(mage.getUniqueId(),
                List.of(new SkillAugmentTier(augment, 1, mock(AugmentItemTypes.class))));
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(base)),
                List.of(MageOverrides.ballLightning(base, (own, hover, pulse, radius, share) ->
                        new BallLightningInteraction(own, mock(Champions.class), damageEvents, hover, pulse, radius,
                                share))));

        final BallLightningInteraction bound = assertInstanceOf(BallLightningInteraction.class,
                overrides.override(mage, lightningOrb, SkillType.AXE, base));
        assertSame(lightningOrb, bound.getSkill());
        assertEquals(2.0, bound.getDuration(), DELTA);
        assertEquals(0.5, bound.getInterval(), DELTA);
        assertEquals(3.0, bound.getRadius(), DELTA);
        assertEquals(0.25, bound.getDamageFraction(), DELTA);
        assertNull(overrides.override(enemy, lightningOrb, SkillType.AXE, base));
    }

    @Test
    @DisplayName("a zap deals a quarter of the orb's damage, and the orb lives long enough to hang")
    void zapNumbers() {
        final BallLightningInteraction ball = ballLightning();

        assertEquals(lightningOrb.getDamage(1) * 0.25, ball.zapDamage(mage, 1, ProjectileModifiers.SINGLE), DELTA);
        assertEquals(base.lifetime() + 3000, ball.lifetime());
    }

    @Test
    @DisplayName("the orb hangs where it would burst and zaps an enemy in range 4 times, then bursts and is gone")
    void hangsAndZaps() {
        final BallLightningInteraction ball = ballLightning();
        final ThrowableItem orb = orbAt(new Location(mage.getWorld(), 0, 65, 8)); // 2 blocks from the enemy

        ball.detonate(mage, orb, 1, ProjectileModifiers.SINGLE, new HashSet<>());
        ball.detonate(mage, orb, 1, ProjectileModifiers.SINGLE, new HashSet<>()); // a second trigger changes nothing
        server.getScheduler().performTicks(39);

        final ArgumentCaptor<DamageEvent> zaps = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damageEvents, times(4)).processDamageEvent(zaps.capture());
        for (DamageEvent zap : zaps.getAllValues()) {
            assertSame(enemy, zap.getDamagee());
            assertEquals(lightningOrb.getDamage(1) * 0.25, zap.getDamage(), DELTA);
        }
        assertTrue(orb.getItem().isValid(), "still hanging");

        server.getScheduler().performTicks(2);
        assertFalse(orb.getItem().isValid(), "burst");
        verify(damageEvents, times(5)).processDamageEvent(zaps.capture());
    }

    @Test
    @DisplayName("an enemy outside the zap radius isn't zapped")
    void outOfRange() {
        final BallLightningInteraction ball = ballLightning();
        final ThrowableItem orb = orbAt(new Location(mage.getWorld(), 0, 65, 3)); // 7 blocks from the enemy

        assertTrue(ball.zap(mage, orb, 1, ProjectileModifiers.SINGLE).isEmpty());
    }

    private BallLightningInteraction ballLightning() {
        return new BallLightningInteraction(base, scheduler, damageEvents, 2, 0.5, 3, 0.25);
    }

    private ThrowableItem orbAt(Location at) {
        final Item item = at.getWorld().dropItem(at, new ItemStack(Material.DIAMOND_BLOCK));
        return new ThrowableItem(mock(ThrowableListener.class), item, mage, "Lightning Orb", 10_000, false);
    }
}
