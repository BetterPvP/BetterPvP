package me.mykindos.betterpvp.champions.listeners;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.combat.BowChargeTracker;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.champions.combat.RoleBowService;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Arrows land for the shooter's class damage scaled by how far the bow was drawn, crit only when crit arrows are on,
 * and are removed once spent. A plain crossbow can be barred outright.
 */
@DisplayName("Arrows")
class ArrowListenerTest {

    private final Champions champions = mock(Champions.class);
    private final BowChargeTracker charges = mock(BowChargeTracker.class);
    private final ItemFactory items = mock(ItemFactory.class);
    private final RoleBowService bows = mock(RoleBowService.class);
    private final RoleManager roles = mock(RoleManager.class);
    private final CombatFeaturesService features = mock(CombatFeaturesService.class);
    @SuppressWarnings("unchecked")
    private final TypedConfig<ChampionsCombatConfig> config = mock(TypedConfig.class);
    private ServerMock server;
    private PlayerMock ranger;
    private PlayerMock target;
    private ArrowListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        ranger = server.addPlayer();
        target = server.addPlayer();
        when(champions.isEnabled()).thenReturn(true);
        when(champions.getName()).thenReturn("Champions");
        when(config.get()).thenReturn(combat(false, false));
        when(features.isActive(any())).thenReturn(true);
        when(roles.getRole(ranger)).thenReturn(Optional.of(Role.RANGER));
        when(bows.getArrowDamage(Role.RANGER)).thenReturn(8.0);
        when(bows.getArrowDamage(null)).thenReturn(6.0);
        when(charges.getCharge(any())).thenReturn(1.0f);
        listener = new ArrowListener(champions, charges, items, bows, roles, features, config);
    }

    @AfterEach
    void tearDown() {
        server.getScheduler().cancelTasks(champions);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a fully drawn arrow lands for the shooter's class damage, with no delay")
    void classDamage() {
        final Arrow arrow = arrow(ranger);

        final DamageEvent hit = hit(arrow);
        listener.onArrowDamage(hit);

        assertEquals(8.0, hit.getDamage(), 1e-9);
        assertEquals(0L, hit.getDamageDelay());
    }

    @Test
    @DisplayName("a half drawn arrow lands for half")
    void drawScales() {
        final Arrow arrow = arrow(ranger);
        when(charges.getCharge(arrow)).thenReturn(0.5f);

        final DamageEvent hit = hit(arrow);
        listener.onArrowDamage(hit);

        assertEquals(4.0, hit.getDamage(), 1e-9);
    }

    @Test
    @DisplayName("a shooter with combat features off lands the base arrow damage")
    void inactiveShootersUseTheBase() {
        when(features.isActive(ranger)).thenReturn(false);

        final DamageEvent hit = hit(arrow(ranger));
        listener.onArrowDamage(hit);

        assertEquals(6.0, hit.getDamage(), 1e-9);
        verify(bows, never()).getArrowDamage(Role.RANGER);
    }

    @Test
    @DisplayName("a critical arrow only crits when crit arrows are on")
    void critsFollowTheSetting() {
        final Arrow arrow = arrow(ranger);
        when(arrow.isCritical()).thenReturn(true);

        final DamageEvent off = hit(arrow);
        listener.onArrowDamage(off);

        when(config.get()).thenReturn(combat(true, false));
        final DamageEvent on = hit(arrow);
        listener.onArrowDamage(on);

        assertFalse(off.isCritical());
        assertTrue(on.isCritical());
    }

    @Test
    @DisplayName("a trident keeps its own damage")
    void tridentsAreLeftAlone() {
        final Trident trident = mock(Trident.class);
        when(trident.getShooter()).thenReturn(ranger);

        final DamageEvent hit = hit(trident);
        listener.onArrowDamage(hit);

        assertEquals(3.0, hit.getDamage(), 1e-9);
        verify(bows, never()).getArrowDamage(isNull());
    }

    @Test
    @DisplayName("an arrow is removed once it lands a hit, and two seconds after it hits anything")
    void spentArrowsAreRemoved() {
        final Arrow landed = arrow(ranger);
        when(landed.isValid()).thenReturn(true);
        listener.onArrowHitEntity(hit(landed));
        verify(landed).remove();

        final Arrow stuck = arrow(ranger);
        final ProjectileHitEvent event = mock(ProjectileHitEvent.class);
        when(event.getEntity()).thenReturn(stuck);
        listener.onArrowHit(event);
        server.getScheduler().performTicks(39);
        verify(stuck, never()).remove();
        server.getScheduler().performTicks(1);
        verify(stuck).remove();
    }

    @Test
    @DisplayName("a plain crossbow can't fire when crossbows are barred, a custom one still can")
    void barredCrossbows() {
        when(config.get()).thenReturn(combat(false, true));
        final ItemStack plain = new ItemStack(Material.CROSSBOW);
        final ItemStack custom = new ItemStack(Material.CROSSBOW);
        // The two stacks are equal, so the custom one is told apart by identity
        when(items.isCustomItem(argThat(stack -> stack == custom))).thenReturn(true);

        final EntityShootBowEvent plainShot = shot(plain);
        listener.onShootCrossbow(plainShot);
        final EntityShootBowEvent customShot = shot(custom);
        listener.onShootCrossbow(customShot);

        verify(plainShot).setCancelled(true);
        verify(customShot, never()).setCancelled(true);
    }

    private EntityShootBowEvent shot(ItemStack bow) {
        final EntityShootBowEvent shot = mock(EntityShootBowEvent.class);
        when(shot.getEntity()).thenReturn(ranger);
        when(shot.getBow()).thenReturn(bow);
        return shot;
    }

    private static Arrow arrow(Player shooter) {
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(shooter);
        return arrow;
    }

    private DamageEvent hit(AbstractArrow arrow) {
        final DamageSource source = mock(DamageSource.class);
        when(source.isIndirect()).thenReturn(true);
        when(source.getDirectEntity()).thenReturn(arrow);
        return new DamageEvent(target, ranger, arrow, source,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.PROJECTILE), 3.0);
    }

    private static ChampionsCombatConfig combat(boolean critArrows, boolean crossbowsDisabled) {
        return new ChampionsCombatConfig(critArrows, 6.0, crossbowsDisabled, true, 1.5, 0.8);
    }
}
