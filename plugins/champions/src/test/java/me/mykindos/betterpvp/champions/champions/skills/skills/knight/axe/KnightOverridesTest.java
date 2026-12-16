package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightOverrides;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * The Knight's behaviour overrides (CLANS-220): Juggernaut rewrites Bulls Charge, Boomerang rewrites Magnetic Axe,
 * only for the player holding the crystal, and swapping the crystal swaps the behaviour cleanly.
 */
@DisplayName("Knight behaviour overrides")
class KnightOverridesTest {

    private static final double HIT = 6.0;

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final EffectManager effects = mock(EffectManager.class, RETURNS_DEEP_STUBS);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private PlayerMock enemy;
    private ActorStateStore state;
    private BullsCharge bullsCharge;
    private BullsChargeInteraction bullsChargeBase;
    private MagneticAxeInteraction magneticAxeBase;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        enemy = server.addPlayer("Enemy");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        state = InteractionRuns.state();

        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        final Champions champions = mock(Champions.class);
        org.mockito.Mockito.when(champions.getConfig("skills/skills")).thenReturn(config);
        bullsCharge = new BullsCharge(champions, mock(ChampionsManager.class));
        bullsCharge.loadConfig();
        final MagneticAxe magneticAxe = new MagneticAxe(champions, mock(ChampionsManager.class));
        magneticAxe.loadConfig();

        bullsChargeBase = new BullsChargeInteraction(bullsCharge, levels, costs, effects, state);
        magneticAxeBase = mock(MagneticAxeInteraction.class);
        org.mockito.Mockito.when(magneticAxeBase.getSkill()).thenReturn(magneticAxe);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(bullsChargeBase, magneticAxeBase)),
                List.of(KnightOverrides.juggernaut(bullsChargeBase, (own, carry, stun) ->
                                new JuggernautInteraction(own, levels, costs, effects, state, damage, carry, stun)),
                        KnightOverrides.boomerang(magneticAxeBase,
                                (own, multiplier) -> new BoomerangInteraction(own, levels, costs, multiplier))));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Only the augmented player, clean switch-over

    @Test
    @DisplayName("Juggernaut replaces Alice's Bulls Charge with its 2 s carry and 1 s stun; Bob keeps Bulls Charge")
    void juggernautOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("juggernaut", 1)));

        final JuggernautInteraction juggernaut = assertInstanceOf(JuggernautInteraction.class,
                overrides.override(alice, bullsCharge, SkillType.AXE, bullsChargeBase));
        assertSame(bullsCharge, juggernaut.getSkill());
        assertEquals(2.0, juggernaut.getCarrySeconds());
        assertEquals(1.0, juggernaut.getStunSeconds());
        assertEquals(3, juggernaut.getBackground().size(), "hit, struck and the carry tick");
        assertNull(overrides.override(bob, bullsCharge, SkillType.AXE, bullsChargeBase));
    }

    @Test
    @DisplayName("Boomerang replaces Alice's Magnetic Axe at 90% damage; Bob keeps Magnetic Axe")
    void boomerangOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("boomerang", 1)));
        final BoomerangInteraction boomerang = assertInstanceOf(BoomerangInteraction.class,
                overrides.override(alice, magneticAxeBase.getSkill(), SkillType.AXE, magneticAxeBase));
        assertEquals(0.90, boomerang.getDamageMultiplier(), 1e-9);
        assertNull(overrides.override(bob, magneticAxeBase.getSkill(), SkillType.AXE, magneticAxeBase));
    }

    @Test
    @DisplayName("each override only rewrites its own skill")
    void ownSkillOnly() {
        held.put(alice.getUniqueId(), List.of(tier("boomerang", 1)));
        assertNull(overrides.override(alice, bullsCharge, SkillType.AXE, bullsChargeBase));
        held.put(alice.getUniqueId(), List.of(tier("juggernaut", 1)));
        assertNull(overrides.override(alice, magneticAxeBase.getSkill(), SkillType.AXE, magneticAxeBase));
    }

    @Test
    @DisplayName("the same crystal, or another copy of it, keeps the same node; no crystal swaps it back")
    void cleanSwitchOver() {
        held.put(alice.getUniqueId(), List.of(tier("boomerang", 1)));
        final SkillInteractionBinding first = overrides.override(alice, magneticAxeBase.getSkill(), SkillType.AXE,
                magneticAxeBase);
        assertSame(first, overrides.override(alice, magneticAxeBase.getSkill(), SkillType.AXE, magneticAxeBase));

        held.put(alice.getUniqueId(), List.of(tier("boomerang", 1)));
        assertSame(first, overrides.override(alice, magneticAxeBase.getSkill(), SkillType.AXE, magneticAxeBase));

        held.remove(alice.getUniqueId());
        assertNull(overrides.override(alice, magneticAxeBase.getSkill(), SkillType.AXE, magneticAxeBase),
                "without the crystal Alice is back on Magnetic Axe");
    }

    // MARK: Juggernaut's carry

    @Test
    @DisplayName("a charging hit picks the enemy up instead of slowing them, and holds the knockback guard")
    void hitPicksUp() {
        final JuggernautInteraction juggernaut = juggernaut();
        charging(alice);
        final DamageEvent hit = melee(enemy, alice);

        juggernaut.hit(alice, hit);

        assertSame(enemy, juggernaut.carried(alice));
        assertFalse(hit.isKnockback());
        assertTrue(bullsChargeBase.running(alice), "the charge lasts the carry");
        verify(effects, never()).addEffect(any(), any(), eq(EffectTypes.SLOWNESS), any(Integer.class), anyLong());
    }

    @Test
    @DisplayName("a hit while not charging, or a second hit while carrying, picks nobody up")
    void onlyTheFirstChargingHit() {
        final JuggernautInteraction juggernaut = juggernaut();
        juggernaut.hit(alice, melee(enemy, alice));
        assertNull(juggernaut.carried(alice));

        charging(alice);
        juggernaut.hit(alice, melee(enemy, alice));
        juggernaut.hit(alice, melee(bob, alice));
        assertSame(enemy, juggernaut.carried(alice));
    }

    @Test
    @DisplayName("in the open the enemy is pulled along in front of the knight")
    void carryPulls() {
        final JuggernautInteraction juggernaut = juggernaut();
        final World world = alice.getWorld();
        alice.teleport(new Location(world, 0.5, 120, 0.5, 0, 0)); // facing +z, in the air
        enemy.teleport(new Location(world, 0.5, 120, 0.5));
        charging(alice);
        juggernaut.hit(alice, melee(enemy, alice));

        juggernaut.carry(alice);

        assertTrue(enemy.getVelocity().getZ() > 0, "pulled ahead of the knight");
        assertSame(enemy, juggernaut.carried(alice));
        verify(damage, never()).processDamageEvent(any());
    }

    @Test
    @DisplayName("a wall ahead slams the enemy: the hit's damage again, a 1 s stun, and the carry ends")
    void wallSlam() {
        final JuggernautInteraction juggernaut = juggernaut();
        final World world = alice.getWorld();
        alice.teleport(new Location(world, 0.5, 120, 0.5, 0, 0));
        enemy.teleport(new Location(world, 0.5, 120, 1.5));
        final Location wall = JuggernautInteraction.ahead(alice.getLocation(), JuggernautInteraction.AHEAD);
        wall.getBlock().setType(Material.STONE);
        charging(alice);
        juggernaut.hit(alice, melee(enemy, alice));

        juggernaut.carry(alice);

        final ArgumentCaptor<DamageEvent> slam = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage).processDamageEvent(slam.capture());
        assertSame(enemy, slam.getValue().getDamagee());
        assertEquals(HIT, slam.getValue().getDamage(), 1e-9);
        verify(effects).addEffect(enemy, alice, EffectTypes.STUN, 1000L);
        assertNull(juggernaut.carried(alice));
        assertFalse(bullsChargeBase.running(alice), "the charge ends with the slam");
    }

    @Test
    @DisplayName("a carry that runs out drops the enemy without a stun")
    void carryRunsOut() {
        final JuggernautInteraction juggernaut = juggernaut();
        charging(alice);
        state.set(alice.getUniqueId(), JuggernautInteraction.CARRY,
                new JuggernautInteraction.Carry(enemy, System.currentTimeMillis() - 1, HIT));

        juggernaut.carry(alice);

        assertNull(juggernaut.carried(alice));
        verify(effects, never()).addEffect(any(), any(), eq(EffectTypes.STUN), anyLong());
        verify(damage, never()).processDamageEvent(any());
    }

    @Test
    @DisplayName("Bob's own Bulls Charge, on the same singleton, still slows on hit and carries nobody")
    void bobKeepsBullsCharge() {
        final JuggernautInteraction juggernaut = juggernaut();
        charging(bob);

        bullsChargeBase.hit(bob, melee(enemy, bob));

        assertNull(juggernaut.carried(bob));
        verify(effects).addEffect(eq(enemy), eq(bob), eq(EffectTypes.SLOWNESS), any(Integer.class), anyLong());
    }

    private JuggernautInteraction juggernaut() {
        held.put(alice.getUniqueId(), List.of(tier("juggernaut", 1)));
        return (JuggernautInteraction) overrides.override(alice, bullsCharge, SkillType.AXE, bullsChargeBase);
    }

    private void charging(Player player) {
        state.set(player.getUniqueId(), BullsChargeInteraction.RUNNING, System.currentTimeMillis() + 5000);
    }

    private static DamageEvent melee(Player damagee, Player damager) {
        return new DamageEvent(damagee, damager, null,
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), HIT, "Melee");
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, items);
    }
}
