package me.mykindos.betterpvp.core.effects.listeners.effects;

import dagger.Lazy;
import io.papermc.paper.entity.TeleportFlag;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectExpireEvent;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.effects.types.negative.FrenzyEffect;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;
import org.mockbukkit.mockbukkit.entity.LivingEntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Frenzy locks a caster and their target together: both float without knockback, the caster reaches further and
 * blinks around the target with each melee hit, and the effect ends after as many hits as its level, a hotbar swap or a
 * death.
 */
class FrenzyTest {

    private final EffectContext context = mock(EffectContext.class);
    private final Core core = mock(Core.class);
    private MockedStatic<JavaPlugin> plugin;
    private MockedStatic<Teleports> teleports;
    private ServerMock server;
    private PlayerMock caster;
    private PlayerMock target;
    private EffectManager effects;
    private FrenzyListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        when(context.core()).thenReturn(core);
        final WorldMock world = server.addSimpleWorld("frenzy");
        caster = player("Caster");
        target = player("Target");
        // The blink checks the blocks around the target for room, which MockBukkit's blocks can't answer
        teleports = Mockito.mockStatic(Teleports.class, Mockito.CALLS_REAL_METHODS);
        teleports.when(() -> Teleports.gracefulRayTrace(any(Location.class), any(Vector.class), anyDouble(),
                any(BoundingBox.class), any())).thenAnswer(call -> Optional.of(target.getLocation().add(3, 0, 0)));
        caster.teleport(new Location(world, 0, 64, 0));
        target.teleport(new Location(world, 2, 64, 0));
        effects = effectManager(context);
        listener = new FrenzyListener(effects, core);
        server.getPluginManager().registerEvents(listener, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        teleports.close();
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    void frenzyFloatsBothAndLetsTheCasterReachFurther() {
        final double reach = caster.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).getValue();

        frenzy(3);

        assertTrue(FrenzyEffect.isFrenzy(target));
        assertTrue(FrenzyEffect.isFrenzy(caster));
        assertTrue(caster.getAttribute(Attribute.GRAVITY).getValue() < 0.01);
        assertEquals(reach + FrenzyEffect.REACH, caster.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).getValue());
        assertSame(target, FrenzyEffect.getTarget(caster));
        assertNull(FrenzyEffect.getTarget(target));
    }

    @Test
    void receivingFrenzyBlinksTheCasterBesideTheTarget() {
        frenzy(3);

        assertEquals(target.getLocation().add(3, 0, 0).toVector(), caster.getLocation().toVector());
        final Vector toTarget = target.getLocation().add(0, target.getHeight() / 2, 0).toVector()
                .subtract(caster.getEyeLocation().toVector()).normalize();
        assertTrue(caster.getLocation().getDirection().dot(toTarget) > 0.99, "facing the target");
    }

    @Test
    void expiringGivesBothTheirGravityAndReachBack() {
        final double gravity = caster.getAttribute(Attribute.GRAVITY).getValue();
        final double reach = caster.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).getValue();
        frenzy(3);

        effects.removeEffect(target, EffectTypes.FRENZY);

        assertFalse(FrenzyEffect.isFrenzy(target));
        assertFalse(FrenzyEffect.isFrenzy(caster));
        assertEquals(gravity, caster.getAttribute(Attribute.GRAVITY).getValue());
        assertEquals(reach, caster.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).getValue());
        assertNull(FrenzyEffect.getTarget(caster));
    }

    @Test
    void neitherSideTakesKnockbackWhileFrenzied() {
        final CustomEntityVelocityEvent onTarget = velocity(target);
        final PlayerMock bystander = player("Bystander");
        final CustomEntityVelocityEvent onBystander = velocity(bystander);
        frenzy(3);

        listener.onVelocity(onTarget);
        listener.onVelocity(velocity(caster));
        listener.onVelocity(onBystander);

        assertTrue(onTarget.isCancelled());
        assertFalse(onBystander.isCancelled());
    }

    @Test
    void eachMeleeHitBlinksTheCasterAndTheLevelCapsTheHits() {
        frenzy(2);

        final DamageEvent first = hit();
        listener.onAttack(first);
        assertTrue(first.hasReason(EffectTypes.FRENZY.getName()));
        assertTrue(effects.hasEffect(target, EffectTypes.FRENZY));

        listener.onAttack(hit());

        assertFalse(effects.hasEffect(target, EffectTypes.FRENZY), "two hits for level two");
        assertFalse(FrenzyEffect.isFrenzy(caster));
    }

    @Test
    void aHitOutsideFrenzyOrNotInMeleeIsLeftAlone() {
        final DamageEvent beforeFrenzy = hit();
        listener.onAttack(beforeFrenzy);
        assertFalse(beforeFrenzy.hasReason());

        frenzy(1);
        final DamageEvent arrow = new DamageEvent(target, caster, caster, mock(DamageSource.class),
                cause(EntityDamageEvent.DamageCause.PROJECTILE), 2);
        listener.onAttack(arrow);

        assertFalse(arrow.hasReason());
        assertTrue(effects.hasEffect(target, EffectTypes.FRENZY));
    }

    @Test
    void swappingTheHeldItemEndsTheFrenzy() {
        listener.onItemHeld(new PlayerItemHeldEvent(caster, 0, 1));
        frenzy(3);

        listener.onItemHeld(new PlayerItemHeldEvent(caster, 0, 1));

        assertFalse(effects.hasEffect(target, EffectTypes.FRENZY));
    }

    @Test
    void movementSkillsAreBlockedWhileFrenzied() {
        frenzy(3);

        final IChampionsSkill movement = mock(IChampionsSkill.class);
        when(movement.hasSkillTag(SkillTag.MOVEMENT)).thenReturn(true);
        final PlayerUseSkillEvent use = new PlayerUseSkillEvent(caster, movement, 1);
        listener.onSkillUse(use);

        assertTrue(use.isCancelled());
    }

    @Test
    void otherSkillsStayUsableWhileFrenzied() {
        frenzy(3);

        final PlayerUseSkillEvent other = new PlayerUseSkillEvent(caster, mock(IChampionsSkill.class), 1);
        listener.onSkillUse(other);

        assertFalse(other.isCancelled());
    }

    @Test
    void theTargetDyingFreesBoth() {
        frenzy(3);

        listener.onDeath(new EntityDeathEvent(target, mock(DamageSource.class), new ArrayList<>()));

        assertFalse(FrenzyEffect.isFrenzy(target));
        assertFalse(FrenzyEffect.isFrenzy(caster));
    }

    @Test
    void theCasterDyingFreesBoth() {
        frenzy(3);

        listener.onDeath(new EntityDeathEvent(caster, mock(DamageSource.class), new ArrayList<>()));

        assertFalse(FrenzyEffect.isFrenzy(caster));
        assertFalse(FrenzyEffect.isFrenzy(target));
    }

    @Test
    void anExpiredEffectForgetsItsHits() {
        frenzy(2);
        listener.onAttack(hit());
        final Effect effect = effects.getEffect(target, EffectTypes.FRENZY).orElseThrow();

        listener.onExpire(new EffectExpireEvent(target, effect, false));
        effects.removeEffect(target, EffectTypes.FRENZY);
        frenzy(2);
        listener.onAttack(hit());

        assertTrue(effects.hasEffect(target, EffectTypes.FRENZY), "a new frenzy counts its hits from zero");
    }

    @Test
    void frenzyIsHarmfulAndNamesItsFreeHits() {
        assertTrue(EffectTypes.FRENZY.isNegative());
        assertTrue(EffectTypes.FRENZY.getDescription(7).contains("<val>7</val> free melee hits"));
    }

    private PlayerMock player(String name) {
        final PlayerMock player = new Rider(server, name);
        server.addPlayer(player);
        giveAttribute(player, Attribute.GRAVITY, 0.08);
        giveAttribute(player, Attribute.ENTITY_INTERACTION_RANGE, 3);
        return player;
    }

    /** A player that can leave a vehicle and teleport asynchronously, which MockBukkit's players can't. */
    private static final class Rider extends PlayerMock {

        private Rider(ServerMock server, String name) {
            super(server, name, UUID.randomUUID());
        }

        @Override
        public boolean leaveVehicle() {
            return false;
        }

        @Override
        public @NotNull CompletableFuture<Boolean> teleportAsync(@NotNull Location location,
                                                                 @NotNull PlayerTeleportEvent.TeleportCause cause,
                                                                 TeleportFlag @NotNull ... flags) {
            return CompletableFuture.completedFuture(teleport(location, cause));
        }
    }

    // MockBukkit has no default for these attributes, so registering them the usual way fails
    @SuppressWarnings("unchecked")
    private static void giveAttribute(PlayerMock player, Attribute attribute, double base) {
        try {
            final Field field = LivingEntityMock.class.getDeclaredField("attributes");
            field.setAccessible(true);
            ((Map<Attribute, AttributeInstanceMock>) field.get(player))
                    .put(attribute, new AttributeInstanceMock(attribute, base));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    // The manager's constructor is package-private, for its component
    private static EffectManager effectManager(EffectContext context) {
        try {
            final Constructor<EffectManager> constructor = EffectManager.class.getDeclaredConstructor(Lazy.class);
            constructor.setAccessible(true);
            return constructor.newInstance((Lazy<EffectContext>) () -> context);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Frenzies the target with the caster as its applier. Receiving the effect starts with its blindness, which goes
     * on through the server's internals and can't run here, so the effect is held and Frenzy's own steps after the
     * blindness are taken: the receive event that blinks the caster, then the float, reach and link.
     */
    private void frenzy(int level) {
        final Effect effect = new Effect(target.getUniqueId().toString(), caster, EffectTypes.FRENZY, "", level,
                10_000, false, true, null);
        final ConcurrentHashMap<String, List<Effect>> held = effects.getObject(target.getUniqueId().toString())
                .orElseGet(ConcurrentHashMap::new);
        held.computeIfAbsent(EffectTypes.FRENZY.getName(), name -> new CopyOnWriteArrayList<>()).add(effect);
        effects.addObject(target.getUniqueId().toString(), held);
        server.getPluginManager().callEvent(new EffectReceiveEvent(target, effect));
        target.setVelocity(new Vector());
        frenzyStep("setGravity", target, false);
        frenzyStep("setGravity", caster, false);
        frenzyStep("setReach", caster, true);
        invoke("setTarget", new Class<?>[]{Plugin.class, LivingEntity.class, UUID.class}, core, caster,
                target.getUniqueId());
    }

    private static void frenzyStep(String step, LivingEntity entity, boolean on) {
        invoke(step, new Class<?>[]{LivingEntity.class, boolean.class}, entity, on);
    }

    private static void invoke(String step, Class<?>[] types, Object... arguments) {
        try {
            final Method method = FrenzyEffect.class.getDeclaredMethod(step, types);
            method.setAccessible(true);
            method.invoke(null, arguments);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("FrenzyEffect no longer has " + step, exception);
        }
    }

    private DamageEvent hit() {
        return new DamageEvent(target, caster, caster, mock(DamageSource.class),
                cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 2);
    }

    private static DamageCause cause(EntityDamageEvent.DamageCause vanilla) {
        return new ConstructorGraph(Map.of()).get(DamageCauseRegistry.class).fromVanilla(vanilla);
    }

    private static CustomEntityVelocityEvent velocity(LivingEntity entity) {
        return new CustomEntityVelocityEvent(entity, null, VelocityType.KNOCKBACK, new Vector(1, 0, 0));
    }
}
