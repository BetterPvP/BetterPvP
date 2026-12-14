package me.mykindos.betterpvp.core.effects.listeners.effects;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.events.ThrowableHitEntityEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.util.TriState;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What new-player protection keeps a player out of: hurting or being hurt by other players, harmful effects from
 * them, being pushed by them and setting each other alight. What they drop or mine stays theirs, and they
 * can't pick up what others dropped.
 */
class ProtectionListenerTest {

    private final EffectManager effects = mock(EffectManager.class);
    private MockedStatic<JavaPlugin> plugin;
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock protectedPlayer;
    private PlayerMock other;
    private ProtectionListener listener;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        world = server.addSimpleWorld("spawn");
        protectedPlayer = server.addPlayer();
        other = server.addPlayer();
        protectedPlayer.teleport(new Location(world, 0.5, 64, 0.5));
        other.teleport(new Location(world, 4.5, 64, 0.5));
        when(effects.hasEffect(any(), any(EffectType.class))).thenReturn(false);
        when(effects.hasEffect(protectedPlayer, EffectTypes.PROTECTION)).thenReturn(true);
        final TypedConfig<ProtectionConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new ProtectionConfig(10.0));
        listener = new ProtectionListener(effects, cooldowns, config);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    void aProtectedPlayerCannotBeHurtByAnotherPlayer() {
        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(other, protectedPlayer);

        listener.onEntityHurtEvent(event);

        assertEquals(Event.Result.DENY, event.getResult());
    }

    @Test
    void aProtectedPlayerCannotHurtAnotherPlayer() {
        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(protectedPlayer, other);

        listener.onEntityHurtEvent(event);

        assertEquals(Event.Result.DENY, event.getResult());
    }

    @Test
    void unprotectedPlayersFightAsNormal() {
        final EntityCanHurtEntityEvent event = new EntityCanHurtEntityEvent(other, server.addPlayer());

        listener.onEntityHurtEvent(event);

        assertEquals(Event.Result.ALLOW, event.getResult());
    }

    @Test
    void anotherPlayersHarmfulEffectDoesNotReachAProtectedPlayer() {
        final EffectReceiveEvent event = receive(protectedPlayer, other, true);

        listener.onEffectReceive(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void aProtectedPlayerCannotGiveAnotherAHarmfulEffect() {
        final EffectReceiveEvent event = receive(other, protectedPlayer, true);

        listener.onEffectReceive(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void aProtectedPlayerStillGetsTheirOwnAndHelpfulEffects() {
        final EffectReceiveEvent own = receive(protectedPlayer, protectedPlayer, true);
        final EffectReceiveEvent helpful = receive(protectedPlayer, other, false);

        listener.onEffectReceive(own);
        listener.onEffectReceive(helpful);

        assertFalse(own.isCancelled());
        assertFalse(helpful.isCancelled());
    }

    @Test
    void aProtectedPlayerIsNotPushedByOthersButCanPushThemself() {
        final CustomEntityVelocityEvent pushed = push(protectedPlayer, other);
        final CustomEntityVelocityEvent self = push(protectedPlayer, protectedPlayer);

        listener.onCustomVelocity(pushed);
        listener.onCustomVelocity(self);

        assertTrue(pushed.isCancelled());
        assertFalse(self.isCancelled());
    }

    @Test
    void protectedPlayersNeitherSetNorCatchFireFromOthers() {
        final EntityCombustByEntityEvent setsFire = new EntityCombustByEntityEvent(protectedPlayer, other, 5f);
        final EntityCombustByEntityEvent catchesFire = new EntityCombustByEntityEvent(other, protectedPlayer, 5f);

        listener.onSetFire(setsFire);
        listener.onSetFire(catchesFire);

        assertTrue(setsFire.isCancelled());
        assertTrue(catchesFire.isCancelled());
    }

    @Test
    void aProtectedPlayerIsLeftOutOfAnotherPlayersNearbyTargets() {
        final List<KeyValue<Player, EntityProperty>> nearby = new ArrayList<>(List.of(
                new KeyValue<>(protectedPlayer, EntityProperty.ENEMY),
                new KeyValue<>(server.addPlayer(), EntityProperty.ENEMY)));
        final FetchNearbyEntityEvent<Player> event = new FetchNearbyEntityEvent<>(other, other.getLocation(), nearby,
                EntityProperty.ENEMY);

        listener.onFetchNearbyEntity(event);

        assertEquals(1, event.getEntities().size());
        assertFalse(event.getEntities().stream().anyMatch(entry -> entry.get() == protectedPlayer));
    }

    @Test
    void aProtectedPlayerCannotPickUpWhatOthersDroppedAndIsToldOnce() {
        final Item dropped = drop(other);
        when(cooldowns.use(protectedPlayer, "protectionitempickup", 5.0, false)).thenReturn(true, false);
        final EntityPickupItemEvent first = new EntityPickupItemEvent(protectedPlayer, dropped, 0);
        final EntityPickupItemEvent again = new EntityPickupItemEvent(protectedPlayer, dropped, 0);

        listener.onItemPickup(first);
        assertEquals("core.effect.protection.cannot_pickup",
                ((TranslatableComponent) protectedPlayer.nextComponentMessage().children().getLast()).key());
        assertEquals("core.prefix.protection", ((TranslatableComponent) protectedPlayer.nextComponentMessage()).key(),
                "the reminder that protection can be turned off");
        listener.onItemPickup(again);

        assertTrue(first.isCancelled());
        assertTrue(again.isCancelled());
        assertNull(protectedPlayer.nextComponentMessage());
    }

    @Test
    void aProtectedPlayerPicksUpWhatTheyDroppedOrWhatIsTheirs() {
        final Item own = drop(protectedPlayer);
        final Item reserved = drop(other);
        reserved.setOwner(protectedPlayer.getUniqueId());
        final EntityPickupItemEvent ownPickup = new EntityPickupItemEvent(protectedPlayer, own, 0);
        final EntityPickupItemEvent reservedPickup = new EntityPickupItemEvent(protectedPlayer, reserved, 0);
        final EntityPickupItemEvent unprotected = new EntityPickupItemEvent(other, drop(protectedPlayer), 0);

        listener.onItemPickup(ownPickup);
        listener.onItemPickup(reservedPickup);
        listener.onItemPickup(unprotected);

        assertFalse(ownPickup.isCancelled());
        assertFalse(reservedPickup.isCancelled());
        assertFalse(unprotected.isCancelled());
    }

    @Test
    void whatAProtectedPlayerDropsOrMinesIsMarkedAsTheirs() {
        final Item dropped = world.dropItem(protectedPlayer.getLocation(), new ItemStack(Material.STONE));
        final Item mined = world.dropItem(protectedPlayer.getLocation(), new ItemStack(Material.COBBLESTONE));
        final Item otherDrop = world.dropItem(other.getLocation(), new ItemStack(Material.STONE));
        final Block block = world.getBlockAt(0, 63, 0);

        listener.onDropItem(new PlayerDropItemEvent(protectedPlayer, dropped));
        listener.onBlockBreak(new BlockDropItemEvent(block, block.getState(), protectedPlayer,
                new ArrayList<>(List.of(mined))));
        listener.onDropItem(new PlayerDropItemEvent(other, otherDrop));

        assertEquals(protectedPlayer.getUniqueId(), dropped.getThrower());
        assertEquals(protectedPlayer.getUniqueId(), mined.getThrower());
        assertNull(otherDrop.getThrower());
    }

    @Test
    void aCancelledOrUnprotectedBreakMarksNothing() {
        final Item mined = world.dropItem(other.getLocation(), new ItemStack(Material.COBBLESTONE));
        final Block block = world.getBlockAt(0, 63, 0);
        final BlockDropItemEvent cancelled = new BlockDropItemEvent(block, block.getState(), protectedPlayer,
                new ArrayList<>(List.of(mined)));
        cancelled.setCancelled(true);

        listener.onBlockBreak(cancelled);
        listener.onBlockBreak(new BlockDropItemEvent(block, block.getState(), other, new ArrayList<>(List.of(mined))));

        assertNull(mined.getThrower());
    }

    @Test
    void damageBetweenAProtectedPlayerAndAnotherIsCancelledAndTheAttackerTold() {
        final DamageEvent onProtected = damage(other, protectedPlayer);
        final DamageEvent byProtected = damage(protectedPlayer, other);
        final DamageEvent fair = damage(other, server.addPlayer());

        listener.entDamage(onProtected);
        listener.entDamage(byProtected);
        listener.entDamage(fair);

        assertTrue(onProtected.isCancelled());
        assertTrue(byProtected.isCancelled());
        assertFalse(fair.isCancelled());
        assertEquals("core.effect.protection.target_protected",
                ((TranslatableComponent) other.nextComponentMessage().children().getLast()).key());
        assertEquals("core.effect.protection.cannot_damage",
                ((TranslatableComponent) protectedPlayer.nextComponentMessage().children().getLast()).key());
    }

    @Test
    void aThrowableBetweenAProtectedPlayerAndAnotherHitsNothing() {
        final ThrowableHitEntityEvent atProtected = thrown(other, protectedPlayer);
        final ThrowableHitEntityEvent byProtected = thrown(protectedPlayer, other);
        final ThrowableHitEntityEvent fair = thrown(other, server.addPlayer());

        listener.onThrowableHit(atProtected);
        listener.onThrowableHit(byProtected);
        listener.onThrowableHit(fair);

        assertTrue(atProtected.isCancelled());
        assertTrue(byProtected.isCancelled());
        assertFalse(fair.isCancelled());
    }

    @Test
    void aFishingRodDoesNotHookAProtectedPlayer() {
        final FishHook hook = mock(FishHook.class);
        when(hook.getShooter()).thenReturn(other);
        final ProjectileHitEvent hit = new ProjectileHitEvent(hook, protectedPlayer, null, null);

        listener.onFishingRodHit(hit);

        assertTrue(hit.isCancelled());
    }

    @Test
    void aProtectedPlayersFishingRodDoesNotHookAnyone() {
        final FishHook hook = mock(FishHook.class);
        when(hook.getShooter()).thenReturn(protectedPlayer);
        final ProjectileHitEvent hit = new ProjectileHitEvent(hook, other, null, null);

        listener.onFishingRodHit(hit);

        assertTrue(hit.isCancelled());
    }

    private Item drop(PlayerMock thrower) {
        final Item item = world.dropItem(thrower.getLocation(), new ItemStack(Material.STONE));
        item.setThrower(thrower.getUniqueId());
        return item;
    }

    private static DamageEvent damage(PlayerMock damager, PlayerMock damagee) {
        return new DamageEvent(damagee, damager, damager, mock(DamageSource.class),
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK, TriState.NOT_SET), 4.0);
    }

    private static ThrowableHitEntityEvent thrown(PlayerMock thrower, PlayerMock target) {
        final ThrowableItem throwable = mock(ThrowableItem.class);
        when(throwable.getThrower()).thenReturn(thrower);
        return new ThrowableHitEntityEvent(throwable, target);
    }

    private static EffectReceiveEvent receive(LivingEntity target, LivingEntity applier, boolean negative) {
        final EffectType type = new EffectType() {
            @Override
            public String getName() {
                return "Test";
            }

            @Override
            public boolean isNegative() {
                return negative;
            }
        };
        return new EffectReceiveEvent(target, new Effect(target.getUniqueId().toString(), applier, type, "Test", 1,
                1_000, false, true, null));
    }

    private static CustomEntityVelocityEvent push(PlayerMock target, PlayerMock source) {
        return new CustomEntityVelocityEvent(target, source, VelocityType.values()[0], new Vector(1, 0, 0));
    }
}
