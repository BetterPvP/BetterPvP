package me.mykindos.betterpvp.champions.item.scythe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageModifier;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.combat.InteractionDamageModifier;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Scythe of the Fallen Lord's souls: how many a wielder can hold, how they are gained, harvested and lost, and the
 * damage they add.
 */
class ScytheSoulsTest {

    private final DamageLogManager damageLogs = mock(DamageLogManager.class);
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final Player wielder = mock(Player.class, RETURNS_DEEP_STUBS);
    private ScytheOfTheFallenLord scythe;
    private SoulHarvestAbility ability;
    private ScytheData data;
    private MockedStatic<JavaPlugin> lookups;

    @BeforeEach
    void setUp() {
        // The scythe's item types need a server to load
        MockBukkit.mock();
        scythe = mock(ScytheOfTheFallenLord.class);
        ability = new SoulHarvestAbility(mock(Champions.class), damageLogs, mock(EffectManager.class),
                mock(ClientManager.class), itemFactory);
        ability.setScythe(scythe);
        when(scythe.getSoulHarvestAbility()).thenReturn(ability);
        when(wielder.getUniqueId()).thenReturn(UUID.randomUUID());
        data = new ScytheData(scythe, mock(Gamer.class));
    }

    @AfterEach
    void tearDown() {
        if (lookups != null) {
            lookups.close();
        }
        MockBukkit.unmock();
    }

    @Test
    void aWielderHoldsAtMostTheMaximumSouls() {
        assertTrue(data.gainSoul(2));
        assertEquals(2, data.getSoulCount(), 1e-6);

        assertTrue(data.gainSoul(2));
        assertEquals(3, data.getSoulCount(), 1e-6);
        assertFalse(data.canHarvest());
        assertFalse(data.gainSoul(1), "a full scythe takes no more");
    }

    @Test
    void soulsLastTheirExpiryTimeThenDrainButNeverBelowNone() {
        data.gainSoul(1);

        assertFalse(data.tryExpireSoul(0.5), "a fresh soul does not drain");
        assertEquals(1, data.getSoulCount(), 1e-6);

        data.setNextSoulExpiry(System.currentTimeMillis() - 1);
        assertTrue(data.tryExpireSoul(0.5));
        assertEquals(0.5, data.getSoulCount(), 1e-6);
        assertTrue(data.tryExpireSoul(2));
        assertEquals(0, data.getSoulCount(), 1e-6);
    }

    @Test
    void harvestingASoulTakesItsTimeThenTakesItFromTheWorld() {
        final Soul soul = soul(2);
        data.setTargetSoul(soul);
        data.startHarvesting();

        assertTrue(soul.isHarvesting());
        assertFalse(data.attemptHarvest(), "not before the harvest time has passed");

        data.setLastHarvestStart(System.currentTimeMillis() - (long) (ability.getSoulHarvestSeconds() * 1000));
        assertTrue(data.attemptHarvest());
        assertEquals(2, data.getSoulCount(), 1e-6);
        assertFalse(ability.getSouls().containsKey(soul.getUniqueId()));
        assertFalse(data.isHarvesting());
    }

    @Test
    void lettingGoStopsTheHarvestAndFreesTheSoul() {
        final Soul soul = soul(1);
        data.setTargetSoul(soul);
        data.startHarvesting();

        data.stopHarvesting();

        assertFalse(data.isHarvesting());
        assertFalse(soul.isHarvesting());
        assertTrue(ability.getSouls().containsKey(soul.getUniqueId()));
    }

    @Test
    void eachSoulAddsItsShareOfTheMaximumBonusToAMeleeHit() {
        track(2);
        final DamageEvent hit = meleeHitBy(wielder);

        ability.onDamage(hit);

        final ArgumentCaptor<DamageModifier> modifier = ArgumentCaptor.forClass(DamageModifier.class);
        verify(hit).addModifier(modifier.capture());
        final InteractionDamageModifier flat = (InteractionDamageModifier) modifier.getValue();
        // Four bonus damage at three souls, so two souls add two thirds of it
        assertEquals(4.0 * 2 / 3, flat.apply(hit).getDamageOperand(), 1e-6);
    }

    @Test
    void aScytheWithNoSoulsAddsNothing() {
        track(0);
        final DamageEvent hit = meleeHitBy(wielder);

        ability.onDamage(hit);

        verify(hit, never()).addModifier(any());
    }

    @Test
    void killingAPlayerWithTheScytheGivesTheKillerTheirSoul() {
        track(0);
        // The harvest effect is scheduled on the plugin and played at the wielder
        when(data.getGamer().getPlayer()).thenReturn(wielder);
        final Champions plugin = mock(Champions.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getName()).thenReturn("Champions");
        lookups = mockStatic(JavaPlugin.class, CALLS_REAL_METHODS);
        lookups.when(() -> JavaPlugin.getPlugin(Champions.class)).thenReturn(plugin);
        when(scythe.isHoldingWeapon(wielder)).thenReturn(true);
        final Player victim = mock(Player.class, RETURNS_DEEP_STUBS);
        when(victim.getUniqueId()).thenReturn(UUID.randomUUID());
        final DamageLog log = mock(DamageLog.class);
        when(log.getDamager()).thenReturn(wielder);
        final DamageCause melee = mock(DamageCause.class);
        when(melee.getCategories()).thenReturn(List.of(DamageCauseCategory.MELEE));
        when(log.getDamageCause()).thenReturn(melee);
        when(damageLogs.getLastDamager(victim)).thenReturn(log);

        ability.onDeath(new EntityDeathEvent(victim, mock(DamageSource.class), List.of()));

        assertEquals(ability.getSoulsPerPlayer(), ability.getPlayerData().get(wielder.getUniqueId()).getSoulCount(), 1e-6);
    }

    @Test
    void dyingLosesEverySoul() {
        track(3);

        ability.clearSoulData(wielder);

        assertEquals(0, ability.getPlayerData().get(wielder.getUniqueId()).getSoulCount(), 1e-6);
    }

    @Test
    void aHitFromAWielderWithNoSoulDataAddsNothingRatherThanFailing() {
        // Holding the scythe, but not tracked
        final DamageEvent hit = meleeHitBy(wielder);

        assertDoesNotThrow(() -> ability.onDamage(hit));
        verify(hit, never()).addModifier(any());
    }

    @Test
    void aScytheKillByAWielderWithNoSoulDataGivesNothingRatherThanFailing() {
        // Holding the scythe, but not tracked
        when(scythe.isHoldingWeapon(wielder)).thenReturn(true);
        final Player victim = mock(Player.class, RETURNS_DEEP_STUBS);
        when(victim.getUniqueId()).thenReturn(UUID.randomUUID());
        final DamageLog log = mock(DamageLog.class);
        when(log.getDamager()).thenReturn(wielder);
        final DamageCause melee = mock(DamageCause.class);
        when(melee.getCategories()).thenReturn(List.of(DamageCauseCategory.MELEE));
        when(log.getDamageCause()).thenReturn(melee);
        when(damageLogs.getLastDamager(victim)).thenReturn(log);

        assertDoesNotThrow(() -> ability.onDeath(new EntityDeathEvent(victim, mock(DamageSource.class), List.of())));
        assertFalse(ability.getPlayerData().containsKey(wielder.getUniqueId()));
    }

    /** Tracks the wielder as holding the scythe with {@code souls} souls. */
    private void track(double souls) {
        data.setSoulCount(souls);
        ability.getPlayerData().put(wielder.getUniqueId(), data);
    }

    private DamageEvent meleeHitBy(Player damager) {
        final DamageEvent hit = mock(DamageEvent.class);
        final DamageCause melee = mock(DamageCause.class);
        when(melee.getCategories()).thenReturn(List.of(DamageCauseCategory.MELEE));
        when(hit.getCause()).thenReturn(melee);
        when(hit.getDamager()).thenReturn(damager);
        final ItemStack held = mock(ItemStack.class);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemInMainHand()).thenReturn(held);
        when(damager.getInventory()).thenReturn(inventory);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(scythe);
        when(itemFactory.fromItemStack(held)).thenReturn(Optional.of(instance));
        return hit;
    }

    private Soul soul(double count) {
        final Soul soul = new Soul(null, UUID.randomUUID(), mock(Location.class), System.currentTimeMillis(), count);
        ability.getSouls().put(soul.getUniqueId(), soul);
        return soul;
    }
}
