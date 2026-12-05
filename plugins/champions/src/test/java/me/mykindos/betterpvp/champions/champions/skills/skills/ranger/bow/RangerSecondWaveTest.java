package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.Agility;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.AgilityInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.FleetfootInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurst;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurstInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDagger;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDaggerInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatFloors;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.OverrideStatModifier;
import me.mykindos.betterpvp.champions.item.augment.TestOverrideStats;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Ranger's second-wave overrides (CLANS-301): each crystal rewrites its skill for the player holding it only, with
 * its catalogue values, and the Tri-Shot and Roped Arrow rewrites do what their crystal says.
 */
@DisplayName("Ranger second-wave overrides")
class RangerSecondWaveTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final ActorStateStore state = InteractionRuns.state();
    private final SkillProjectiles projectiles = mock(SkillProjectiles.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final SkillCooldowns cooldowns = mock(SkillCooldowns.class);
    private final SkillCharges charges = mock(SkillCharges.class);
    private final PreparedArrows arrows = mock(PreparedArrows.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private WindDaggerInteraction windDagger;
    private AgilityInteraction agility;
    private WindBurstInteraction windBurst;
    private TriShotInteraction triShot;
    private RopedArrowInteraction ropedArrow;
    private AugmentSkillOverrides overrides;
    private SkillStatService stats;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class, RETURNS_DEEP_STUBS);
        final TriShot triShotSkill = new TriShot(champions, manager, state);
        triShotSkill.loadConfig();
        final RopedArrow ropedArrowSkill = new RopedArrow(champions, manager);
        ropedArrowSkill.loadConfig();

        windDagger = interaction(WindDaggerInteraction.class, skill(WindDagger.class, "Wind Dagger", SkillType.SWORD));
        agility = interaction(AgilityInteraction.class, skill(Agility.class, "Agility", SkillType.AXE));
        windBurst = interaction(WindBurstInteraction.class, skill(WindBurst.class, "Wind Burst", SkillType.AXE));
        triShot = interaction(TriShotInteraction.class, triShotSkill);
        ropedArrow = interaction(RopedArrowInteraction.class, ropedArrowSkill);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(windDagger, agility, windBurst, triShot, ropedArrow)),
                List.of(RangerOverrides.twinGale(own -> new ChargesInteraction<>(own, charges)),
                        RangerOverrides.fleetfoot(agility, (own, speed) -> new FleetfootInteraction(own, levels, costs,
                                mock(EffectManager.class), state, speed)),
                        RangerOverrides.tailwind(own -> new ChargesInteraction<>(own, charges)),
                        RangerOverrides.quickdraw(triShot, (own, perHit) -> new QuickdrawInteraction(own, levels, costs,
                                state, projectiles, damage, cooldowns, perHit)),
                        RangerOverrides.volley(triShot,
                                own -> new VolleyInteraction(own, levels, costs, state, projectiles, damage)),
                        RangerOverrides.doubleTether(ropedArrow, own -> new DoubleTetherInteraction(own, levels, costs,
                                arrows, mock(TaskScheduler.class), mock(EffectManager.class), charges))));
        stats = new SkillStatService(Set.of(TestOverrideStats.of(overrides)), SkillStatFloors::defaults);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Catalogue

    @Test
    @DisplayName("each crystal is a single-tier Ranger override at its rarity")
    void catalogue() {
        assertCrystal("twin-gale", WindDagger.class, ItemRarity.MYTHICAL);
        assertCrystal("fleetfoot", Agility.class, ItemRarity.EPIC);
        assertCrystal("tailwind", WindBurst.class, ItemRarity.LEGENDARY);
        assertCrystal("quickdraw", TriShot.class, ItemRarity.LEGENDARY);
        assertCrystal("volley", TriShot.class, ItemRarity.MYTHICAL);
        assertCrystal("double-tether", RopedArrow.class, ItemRarity.MYTHICAL);
    }

    // MARK: Twin Gale, Tailwind

    @Test
    @DisplayName("Twin Gale gives Alice's Wind Dagger 2 charges; Bob keeps one")
    void twinGale() {
        held.put(alice.getUniqueId(), List.of(tier("twin-gale")));

        assertInstanceOf(ChargesInteraction.class,
                overrides.override(alice, windDagger.getSkill(), SkillType.SWORD, windDagger));
        assertEquals(2, stats.apply(alice, windDagger.getSkill(), SkillStat.CHARGES, 1));
        assertNull(overrides.override(bob, windDagger.getSkill(), SkillType.SWORD, windDagger));
        assertEquals(1, stats.apply(bob, windDagger.getSkill(), SkillStat.CHARGES, 1));
    }

    @Test
    @DisplayName("Tailwind gives Alice's Wind Burst 2 charges; Bob keeps one")
    void tailwind() {
        held.put(alice.getUniqueId(), List.of(tier("tailwind")));

        assertInstanceOf(ChargesInteraction.class,
                overrides.override(alice, windBurst.getSkill(), SkillType.AXE, windBurst));
        assertEquals(2, stats.apply(alice, windBurst.getSkill(), SkillStat.CHARGES, 1));
        assertNull(overrides.override(bob, windBurst.getSkill(), SkillType.AXE, windBurst));
        assertEquals(1, stats.apply(bob, windBurst.getSkill(), SkillStat.CHARGES, 1));
    }

    // MARK: Fleetfoot

    @Test
    @DisplayName("Fleetfoot rewrites Alice's Agility to give Speed IV; Bob keeps Agility")
    void fleetfoot() {
        held.put(alice.getUniqueId(), List.of(tier("fleetfoot")));

        final FleetfootInteraction fleetfoot = assertInstanceOf(FleetfootInteraction.class,
                overrides.override(alice, agility.getSkill(), SkillType.AXE, agility));
        assertSame(agility.getSkill(), fleetfoot.getSkill());
        assertEquals(4, fleetfoot.getSpeedLevel());
        assertNull(overrides.override(bob, agility.getSkill(), SkillType.AXE, agility));
    }

    // MARK: Quickdraw

    @Test
    @DisplayName("Quickdraw rewrites Alice's Tri-Shot, 1 s off its cooldown per hit; Bob keeps Tri-Shot")
    void quickdrawOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("quickdraw")));

        final QuickdrawInteraction quickdraw = assertInstanceOf(QuickdrawInteraction.class,
                overrides.override(alice, triShot.getSkill(), SkillType.BOW, triShot));
        assertEquals(1.0, quickdraw.getSecondsPerHit(), 1e-9);
        assertNull(overrides.override(bob, triShot.getSkill(), SkillType.BOW, triShot));
    }

    @Test
    @DisplayName("a Quickdraw hit after the volley takes 1 s off the cooldown at once")
    void quickdrawReducesRunningCooldown() {
        final QuickdrawInteraction quickdraw = quickdraw();

        quickdraw.tridentLanded(alice, 1, thrown(true));

        verify(cooldowns).reduce(alice, triShot.getSkill(), 1.0);
    }

    @Test
    @DisplayName("Quickdraw hits while the volley is still readied are taken off once its cooldown starts")
    void quickdrawBanksUntilThrown() {
        final QuickdrawInteraction quickdraw = quickdraw();
        state.set(alice.getUniqueId(), TriShot.VOLLEY, new TriShot.Volley(3, ProjectileModifiers.SINGLE));

        final Skill skill = triShot.getSkill();
        quickdraw.tridentLanded(alice, 1, thrown(true));
        quickdraw.tridentLanded(alice, 1, thrown(true));
        verify(cooldowns, never()).reduce(eq(alice), eq(skill), anyDouble());

        state.remove(alice.getUniqueId(), TriShot.VOLLEY);
        quickdraw.volleyThrown(alice, 1);
        verify(cooldowns).reduce(alice, skill, 2.0);
        assertTrue(state.get(alice.getUniqueId(), QuickdrawInteraction.BANKED).isEmpty());
    }

    // MARK: Volley

    @Test
    @DisplayName("Volley rewrites Alice's Tri-Shot; Bob keeps Tri-Shot")
    void volleyOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("volley")));

        assertInstanceOf(VolleyInteraction.class, overrides.override(alice, triShot.getSkill(), SkillType.BOW, triShot));
        assertNull(overrides.override(bob, triShot.getSkill(), SkillType.BOW, triShot));
    }

    @Test
    @DisplayName("a hit with one of the volley's own tridents adds one trident to the readied volley, once per trident")
    void volleyGivesBackWhileReadied() {
        final VolleyInteraction volley = volley();
        final TriShot.Volley readied = new TriShot.Volley(3, ProjectileModifiers.SINGLE);
        state.set(alice.getUniqueId(), TriShot.VOLLEY, readied);
        final TriShotInteraction.Thrown own = thrown(true);

        volley.tridentLanded(alice, 1, own);
        assertEquals(4, readied.size());
        volley.tridentLanded(alice, 1, own);
        assertEquals(4, readied.size(), "a trident gives one back at most, even if it pierces");
        volley.tridentLanded(alice, 1, thrown(false));
        assertEquals(4, readied.size(), "a given-back trident gives nothing back");
    }

    @Test
    @DisplayName("after the volley is thrown, a hit readies one given-back trident that starts no cooldown")
    void volleyGivesBackAfterThrown() {
        final VolleyInteraction volley = volley();

        volley.tridentLanded(alice, 1, thrown(true));

        final TriShot.Volley readied = state.get(alice.getUniqueId(), TriShot.VOLLEY).orElseThrow();
        assertEquals(1, readied.size());
        assertFalse(readied.nextIsOwn(), "the trident is given back, so it gives nothing back itself");
        assertFalse(readied.isStartsCooldown());
    }

    @Test
    @DisplayName("a volley's own tridents come first, the given-back ones after")
    void ownTridentsFirst() {
        final TriShot.Volley readied = new TriShot.Volley(2, ProjectileModifiers.SINGLE);
        readied.giveBack();

        assertTrue(readied.nextIsOwn());
        readied.shoot(0);
        assertTrue(readied.nextIsOwn());
        readied.shoot(0);
        assertFalse(readied.nextIsOwn());
        assertEquals(3, readied.size());
        assertTrue(readied.isStartsCooldown());
    }

    // MARK: Double Tether

    @Test
    @DisplayName("Double Tether gives Alice's Roped Arrow 2 charges, paid per click; Bob keeps Roped Arrow")
    void doubleTether() {
        held.put(alice.getUniqueId(), List.of(tier("double-tether")));
        final Skill skill = ropedArrow.getSkill();

        final DoubleTetherInteraction tether = assertInstanceOf(DoubleTetherInteraction.class,
                overrides.override(alice, skill, SkillType.BOW, ropedArrow));
        assertEquals(2, stats.apply(alice, skill, SkillStat.CHARGES, 1));
        assertNull(overrides.override(bob, skill, SkillType.BOW, ropedArrow));
        assertEquals(1, stats.apply(bob, skill, SkillStat.CHARGES, 1));

        when(charges.pay(alice, skill, 1)).thenReturn(SkillCosts.Outcome.PAID);
        assertEquals(SkillCosts.Outcome.PAID, tether.payCosts(alice, 1, new InteractionContext()));
        verify(charges).pay(alice, skill, 1);
    }

    @Test
    @DisplayName("Double Tether fires on the click, even with a shot readied, and never takes Multishot's arrows")
    void doubleTetherFiresOnClick() {
        final DoubleTetherInteraction tether = new DoubleTetherInteraction(ropedArrow, levels, costs, arrows,
                mock(TaskScheduler.class), mock(EffectManager.class), charges);
        when(arrows.isPrepared(alice, ropedArrow.getSkill())).thenReturn(true);

        assertNull(tether.beforeCosts(alice, 1, new InteractionContext()));
        assertFalse(tether.allowsExtraProjectiles());
    }

    private void assertCrystal(String id, Class<? extends Skill> skill, ItemRarity rarity) {
        final SkillAugment augment = catalogue.get(id);
        assertEquals(1, augment.getTiers(), id);
        assertEquals(rarity, augment.rarity(1), id);
        assertEquals(Role.RANGER, augment.getSkillRole(), id);
        assertEquals(skill, augment.getSkill(), id);
    }

    private QuickdrawInteraction quickdraw() {
        return new QuickdrawInteraction(triShot, levels, costs, state, projectiles, damage, cooldowns, 1.0);
    }

    private VolleyInteraction volley() {
        return new VolleyInteraction(triShot, levels, costs, state, projectiles, damage);
    }

    private static TriShotInteraction.Thrown thrown(boolean own) {
        return new TriShotInteraction.Thrown(mock(Trident.class), ProjectileModifiers.SINGLE, own);
    }

    private static <S extends Skill> S skill(Class<S> type, String name, SkillType slot) {
        final S skill = mock(type);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(slot);
        when(skill.getClassType()).thenReturn(Role.RANGER);
        return skill;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private <I extends SkillInteraction> I interaction(Class<I> type, Skill skill) {
        final I interaction = mock(type);
        when(interaction.getSkill()).thenReturn(skill);
        when(interaction.getTrigger()).thenReturn(InteractionInputs.RIGHT_CLICK);
        when(interaction.getLevels()).thenReturn(levels);
        when(interaction.getCosts()).thenReturn(costs);
        return interaction;
    }

    private SkillAugmentTier tier(String id) {
        return new SkillAugmentTier(catalogue.get(id), 1, items);
    }
}
