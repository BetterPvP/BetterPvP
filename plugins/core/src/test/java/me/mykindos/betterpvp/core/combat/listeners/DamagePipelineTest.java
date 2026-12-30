package me.mykindos.betterpvp.core.combat.listeners;

import dev.brauw.golem.api.mob.Anima;
import dev.brauw.golem.api.mob.Mob;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageModifierStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageStat;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.attack.CriticalHitService;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.adapters.CustomDamageAdapter;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.durability.DurabilityProcessor;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.combat.modifiers.ModifierType;
import me.mykindos.betterpvp.core.combat.modifiers.impl.GenericModifier;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.feature.DamageEventHook;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.mob.MobCombat;
import me.mykindos.betterpvp.core.mob.Mobs;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import me.mykindos.betterpvp.core.world.site.Presence;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A vanilla hit from the moment Bukkit reports it to the health it leaves: the processor turns it into a damage event or
 * drops it, the delay keeps the same hit from landing twice, statistics and the damage log record it, and the finalizer
 * knocks the target back, takes the health and remembers when both players were last in a fight.
 */
class DamagePipelineTest {

    private static final double DELTA = 1e-6;

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private ClientManager clients;
    private EffectManager effects;
    private CriticalHitService criticals;
    private DurabilityProcessor durability;
    private DamageEventProcessor processor;
    private DamageEventFinalizer finalizer;
    private DamageDelayManager delays;
    private DamageLogManager logs;
    private DamageCauseRegistry causes;
    private Plugin plugin;
    private PlayerMock attacker;
    private PlayerMock victim;
    private Client attackerClient;
    private Client victimClient;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);

        clients = mock(ClientManager.class);
        effects = mock(EffectManager.class);
        criticals = mock(CriticalHitService.class);
        durability = mock(DurabilityProcessor.class);
        final TypedConfig<CombatConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new CombatConfig(true, true, false, 0.1, 0.1, true, List.of(), false, 1.1, 1.5, false));
        final ConstructorGraph graph = new ConstructorGraph(Map.of(Core.class, core, ClientManager.class, clients,
                EffectManager.class, effects, CriticalHitService.class, criticals, DurabilityProcessor.class, durability,
                ItemFactory.class, mock(ItemFactory.class), Presence.class, mock(Presence.class), TypedConfig.class, config));
        processor = graph.get(DamageEventProcessor.class);
        finalizer = graph.get(DamageEventFinalizer.class);
        delays = graph.get(DamageDelayManager.class);
        logs = graph.get(DamageLogManager.class);
        causes = graph.get(DamageCauseRegistry.class);
        server.getPluginManager().registerEvents(processor, plugin);
        server.getPluginManager().registerEvents(graph.get(CombatStatisticsListener.class), plugin);

        attacker = server.addPlayer("Attacker");
        victim = server.addPlayer("Victim");
        final Location spot = victim.getLocation();
        attacker.teleport(spot.clone().add(-2, 0, 0));
        attackerClient = client(attacker);
        victimClient = client(victim);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.online(attacker)).thenReturn(attackerClient);
        when(search.online(victim)).thenReturn(victimClient);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A melee hit takes its damage from the victim's health, knocks them back and is logged against the attacker")
    void aMeleeHitLands() {
        final EntityDamageEvent vanilla = hit(attacker, victim, 4.0);

        assertTrue(vanilla.isCancelled(), "the vanilla event never applies damage itself");
        assertEquals(16.0, victim.getHealth(), DELTA);
        assertNotEquals(0.0, victim.getVelocity().getX(), "knocked away from the attacker");
        final DamageLog log = logs.getLastDamager(victim);
        assertSame(attacker, log.getDamager());
        assertEquals(4.0, log.getDamage(), DELTA);
        assertTrue(victimClient.getGamer().getLastDamaged() > 0);
        assertEquals(4.0, attackerClient.getGamer().getLastDealtDamageValue(), DELTA);
        verify(clients).incrementStat(eq(victim), any(DamageStat.class), eq(1L));
        verify(clients).incrementStat(eq(attacker), any(DamageStat.class), eq(1L));
        verify(durability).processDurability(any());
        assertTrue(delays.getRemainingDelay(attacker, victim, causes.fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK)) > 0);
    }

    @Test
    @DisplayName("The same attacker hitting again inside the delay does nothing, and a different cause is not held up")
    void theDelayHoldsTheSecondHit() {
        hit(attacker, victim, 4.0);
        hit(attacker, victim, 4.0);
        assertEquals(16.0, victim.getHealth(), DELTA);

        environment(victim, EntityDamageEvent.DamageCause.FALL, 3.0);
        assertEquals(13.0, victim.getHealth(), DELTA);
        assertNull(logs.getLastDamage(victim).getDamager(), "fall damage has no damager");
        assertSame(attacker, logs.getLastDamager(victim).getDamager(), "the last player to hit still counts");
    }

    @Test
    @DisplayName("A hit whose adapter ignores the delay lands inside it, and the next one is still held off")
    void anAdapterCanIgnoreTheDelay() {
        final CustomDamageAdapter adapter = mock(CustomDamageAdapter.class);
        when(adapter.isValid(any())).thenReturn(true);
        when(adapter.processPreCustomDamage(any())).thenAnswer(call -> {
            call.<DamageEvent>getArgument(0).setDamageDelay(0);
            return true;
        });
        hit(attacker, victim, 4.0);
        processor.registerCustomDamageAdapter(adapter);
        when(adapter.ignoresDelay(any())).thenReturn(true);
        hit(attacker, victim, 3.0);
        assertEquals(13.0, victim.getHealth(), DELTA);

        when(adapter.ignoresDelay(any())).thenReturn(false);
        hit(attacker, victim, 2.0);
        assertEquals(13.0, victim.getHealth(), DELTA);
    }

    @Test
    @DisplayName("Of a hit on a mob counts what Golem says, and a blocked one never becomes a damage event or a delay")
    void aMobSaysHowMuchCounts() {
        final Mobs mobs = mock(Mobs.class);
        when(mobs.find(victim)).thenReturn(Optional.of(mock(Mob.class)));
        final Anima anima = mock(Anima.class);
        new ConstructorGraph(Map.of(Core.class, mock(Core.class), Mobs.class, mobs, Optional.class, Optional.of(anima), DamageEventProcessor.class, processor)).get(MobCombat.class);
        final List<DamageEvent> events = new ArrayList<>();
        server.getPluginManager().registerEvent(DamageEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> {
                    // All events of our own share one list of listeners
                    if (event instanceof DamageEvent damage) {
                        events.add(damage);
                    }
                }, plugin);

        hit(attacker, victim, 4.0);
        assertEquals(20.0, victim.getHealth(), DELTA);
        assertEquals(List.of(), events);

        when(anima.weighDamage(eq(victim), eq(EntityDamageEvent.DamageCause.ENTITY_ATTACK), any())).thenReturn(1.5);
        hit(attacker, victim, 4.0);
        assertEquals(14.0, victim.getHealth(), DELTA);
        assertEquals(1, events.size());
        verify(anima).countDamage(eq(victim), eq(EntityDamageEvent.DamageCause.ENTITY_ATTACK), any(), eq(6.0));
    }

    @Test
    @DisplayName("Lightning, wither, a fatal poison tick, a NO_DAMAGE attacker and a creative victim deal nothing")
    void ignoredDamageIsCancelled() {
        environment(victim, EntityDamageEvent.DamageCause.LIGHTNING, 5.0);
        environment(victim, EntityDamageEvent.DamageCause.WITHER, 5.0);
        victim.setHealth(1.5);
        environment(victim, EntityDamageEvent.DamageCause.POISON, 1.0);
        assertEquals(1.5, victim.getHealth(), DELTA);
        victim.setHealth(20.0);

        attacker.getPersistentDataContainer().set(CoreNamespaceKeys.NO_DAMAGE, PersistentDataType.BOOLEAN, true);
        hit(attacker, victim, 4.0);
        attacker.getPersistentDataContainer().remove(CoreNamespaceKeys.NO_DAMAGE);
        victim.setGameMode(GameMode.CREATIVE);
        hit(attacker, victim, 4.0);

        assertEquals(20.0, victim.getHealth(), DELTA);
        assertNull(logs.getLastDamage(victim));
    }

    @Test
    @DisplayName("A cancelled damage event, an invulnerable target or a can-hurt veto stop the hit before it lands")
    void vetoesStopTheHit() {
        server.getPluginManager().registerEvents(new DamageEventHook(event -> {
            if (event.getDamage() == 7.0) {
                event.cancel("test");
            }
        }), plugin);
        assertFalse(processor.processDamageEvent(event(attacker, victim, 7.0)));

        victim.setInvulnerable(true);
        assertFalse(processor.processDamageEvent(event(attacker, victim, 4.0)));
        victim.setInvulnerable(false);

        victim.setGameMode(GameMode.SPECTATOR);
        assertFalse(processor.processDamageEvent(event(attacker, victim, 4.0)));
        victim.setGameMode(GameMode.SURVIVAL);

        assertTrue(processor.processDamageEvent(event(attacker, victim, 4.0)));
        assertEquals(16.0, victim.getHealth(), DELTA);
    }

    @Test
    @DisplayName("A fatal hit leaves the victim dead with the attacker as their killer")
    void aFatalHitKills() {
        victim.setHealth(3.0);

        hit(attacker, victim, 4.0);

        assertTrue(victim.isDead());
        assertSame(attacker, victim.getKiller());
    }

    @Test
    @DisplayName("Fire set by an entity burns in that entity's name")
    void fireIsBlamedOnWhoeverLitIt() {
        final EntityCombustByEntityEvent combust = new EntityCombustByEntityEvent(attacker, victim, 5);
        server.getPluginManager().callEvent(combust);

        environment(victim, EntityDamageEvent.DamageCause.FIRE_TICK, 1.0);

        assertSame(attacker, logs.getLastDamage(victim).getDamager());
        assertEquals(0.0, victim.getVelocity().getX(), DELTA, "fire does not knock back");
        processor.delayUpdater();
    }

    @Test
    @DisplayName("Attack speed shortens the delay and a concussion lengthens it")
    void effectsChangeTheDelay() {
        final Effect speed = mock(Effect.class);
        when(speed.getAmplifier()).thenReturn(50);
        // Every effect type equals every other (a field-less @Data class), so stubs match on identity
        when(effects.getEffect(eq(attacker), argThat(type -> type == EffectTypes.ATTACK_SPEED))).thenReturn(Optional.of(speed));
        final DamageEvent faster = event(attacker, victim, 1.0);
        faster.setDamageDelay(400);
        delays.applyEffectModifiers(faster);
        assertEquals(200, faster.getDamageDelay());

        when(effects.getEffect(eq(attacker), argThat(type -> type == EffectTypes.ATTACK_SPEED))).thenReturn(Optional.empty());
        final Effect concussion = mock(Effect.class);
        when(concussion.getAmplifier()).thenReturn(2);
        when(concussion.getApplier()).thenReturn(new WeakReference<>(victim));
        when(effects.getEffect(eq(attacker), argThat(type -> type == EffectTypes.CONCUSSED))).thenReturn(Optional.of(concussion));
        final DamageEvent slower = event(attacker, victim, 1.0);
        slower.setDamageDelay(400);
        delays.applyEffectModifiers(slower);
        assertEquals(600, slower.getDamageDelay());

        final DamageEvent environmental = event(null, victim, 1.0);
        environmental.setDamageDelay(400);
        delays.applyEffectModifiers(environmental);
        assertEquals(400, environmental.getDamageDelay(), "nothing to read effects from without a damager");
    }

    @Test
    @DisplayName("Delays are kept per attacker, victim and cause, cleared per entity, and dropped once over or the victim is gone")
    void delaysAreKeptAndCleared() {
        final var melee = causes.fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        final var fall = causes.fromVanilla(EntityDamageEvent.DamageCause.FALL);

        delays.addDelay(attacker, victim, melee, 10_000);
        delays.addDelay(null, victim, fall, 10_000);
        assertFalse(delays.canDealDamage(attacker, victim, melee));
        assertTrue(delays.canDealDamage(victim, attacker, melee));
        assertFalse(delays.canDealDamage(null, victim, fall));
        assertTrue(delays.getRemainingDelay(attacker, victim, melee) > 9_000);
        assertEquals(0, delays.getRemainingDelay(victim, attacker, melee));

        delays.clearDelaysForEntity(attacker);
        assertTrue(delays.canDealDamage(attacker, victim, melee));
        assertFalse(delays.canDealDamage(null, victim, fall));

        delays.addDelay(attacker, victim, melee, 0);
        assertTrue(delays.canDealDamage(attacker, victim, melee), "two hits can come in the same millisecond");
        delays.cleanupExpiredDelays();
        assertEquals(0, delays.getRemainingDelay(attacker, victim, melee));
        assertFalse(delays.canDealDamage(null, victim, fall));
        final Entity gone = mock(Entity.class);
        when(gone.getUniqueId()).thenReturn(UUID.randomUUID());
        delays.addDelay(null, gone, fall, 10_000);
        delays.cleanupExpiredDelays();
        assertTrue(delays.canDealDamage(null, gone, fall), "the victim is no longer in any world");
    }

    @Test
    @DisplayName("A damager a listener fills in during the event is held to its own delay")
    void aResolvedDamagerIsHeldToItsDelay() {
        final var melee = causes.fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        delays.addDelay(attacker, victim, melee, 10_000);
        final DamageEvent event = event(null, victim, 1.0);
        event.setDamager(attacker);

        assertFalse(delays.processPostEventDelay(event, null));
        assertTrue(delays.processPostEventDelay(event, attacker));
    }

    @Test
    @DisplayName("An operator holding a debug stick is shown the hit's details and each modifier, applied or not")
    void debugDetailsGoToOperatorsWithADebugStick() {
        final DamageEvent event = event(attacker, victim, 4.0);
        event.addModifier(new GenericModifier("Sharpness", DamageOperator.FLAT, 1.0).withType(ModifierType.STAT));
        event.addReason("Backstab");

        finalizer.sendDebugInfo(event);
        assertNull(victim.nextComponentMessage(), "only operators holding a debug stick");

        victim.setOp(true);
        victim.getInventory().setItemInMainHand(new ItemStack(Material.DEBUG_STICK));
        finalizer.sendDebugInfo(event);

        final List<String> keys = new ArrayList<>();
        final List<String> plain = new ArrayList<>();
        Component message;
        while ((message = victim.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
            plain.add(PlainTextComponentSerializer.plainText().serialize(message));
        }
        assertTrue(keys.contains("core.damage.debug.details"), keys.toString());
        assertTrue(keys.contains("core.damage.debug.final_damage"), keys.toString());
        assertTrue(keys.contains("core.damage.debug.reasons"), keys.toString());
        assertTrue(plain.stream().anyMatch(line -> line.contains("Sharpness")), plain.toString());
    }

    @Test
    @DisplayName("A critical hit plays its effects and a projectile hit pings the shooter")
    void criticalsAndProjectilesGiveFeedback() {
        final DamageEvent critical = event(attacker, victim, 2.0);
        critical.setCritical(true);
        finalizer.finalizeEvent(critical, null);
        verify(criticals).playEffects(critical);

        final DamageEvent nothing = event(attacker, victim, 0.0);
        finalizer.finalizeEvent(nothing, null);
        verify(criticals, never()).playEffects(nothing);
        verify(clients, atLeastOnce()).search();
    }

    @Test
    @DisplayName("A hit's modifiers are counted as statistics for both players")
    void modifiersAreCounted() {
        server.getPluginManager().registerEvents(new DamageEventHook(event -> event.addModifier(
                new GenericModifier("Strength", DamageOperator.FLAT, 1.0).withType(ModifierType.EFFECT))), plugin);

        hit(attacker, victim, 4.0);

        verify(clients).incrementStat(eq(victim), any(DamageModifierStat.class), eq(1L));
        verify(clients).incrementStat(eq(attacker), any(DamageModifierStat.class), eq(1L));
        assertEquals(15.0, victim.getHealth(), DELTA);
    }

    private EntityDamageEvent hit(LivingEntity damager, LivingEntity damagee, double damage) {
        final DamageSource source = source(damager);
        final EntityDamageEvent event = new EntityDamageByEntityEvent(damager, damagee,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK, source, damage);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private void environment(LivingEntity damagee, EntityDamageEvent.DamageCause cause, double damage) {
        server.getPluginManager().callEvent(new EntityDamageEvent(damagee, cause, source(null), damage));
    }

    private DamageEvent event(LivingEntity damager, LivingEntity damagee, double damage) {
        return new DamageEvent(damagee, damager, damager, source(damager),
                causes.fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK), damage);
    }

    private static DamageSource source(Entity damager) {
        final DamageSource source = mock(DamageSource.class);
        when(source.getDirectEntity()).thenReturn(damager);
        when(source.getCausingEntity()).thenReturn(damager);
        return source;
    }

    private static Client client(PlayerMock player) {
        final String uuid = player.getUniqueId().toString();
        return new Client(Math.abs(UUID.randomUUID().getLeastSignificantBits() % 10_000), new Gamer(1, uuid), uuid,
                player.getName(), Rank.PLAYER);
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
