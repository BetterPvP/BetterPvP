package me.mykindos.betterpvp.champions.item.augment.override;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.CastScope;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileOverride;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.ShadowstepInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.AmbushInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.OverrideStatModifier;
import me.mykindos.betterpvp.champions.item.augment.TestOverrideStats;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The first wave of behaviour augments (CLANS-220), through the real {@link AugmentSkillOverrides} and
 * {@link OverrideStatModifier}: every override changes the skill for the player holding the augment (Alice), and
 * Bob, on the same skill singleton without the augment, keeps the skill's own behaviour and numbers.
 */
@DisplayName("First wave of behaviour augments")
class BehaviourAugmentsTest {

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final List<Runnable> scheduled = new ArrayList<>();
    private final Echoes echoes = new Echoes((task, ticks) -> scheduled.add(task));

    private final Blink blink = skill(Blink.class, "Blink", SkillType.AXE);
    private final Backstab backstab = skill(Backstab.class, "Backstab", SkillType.PASSIVE_B);
    private final Skill thrown = skill(Skill.class, "Thrown", SkillType.SWORD);
    private final Skill piercing = skill(Skill.class, "Piercing", SkillType.SWORD);
    private final Skill slam = skill(Skill.class, "Slam", SkillType.AXE);
    private final Skill roped = skill(Skill.class, "Roped", SkillType.BOW);

    private SkillInteraction<Blink> blinkBase;
    private SkillInteraction<Backstab> backstabBase;
    private Volley thrownBase;
    private Volley piercingBase;
    private Volley ropedBase;
    private Counting slamBase;

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private final Map<UUID, List<SkillAugmentTier>> worn = new HashMap<>();
    private AugmentSkillOverrides overrides;
    private OverrideStatModifier stats;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer();
        bob = server.addPlayer();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        blinkBase = new Counting(blink).as();
        backstabBase = new Counting(backstab).as();
        thrownBase = new Volley(thrown, false);
        piercingBase = new Volley(piercing, true);
        ropedBase = new Volley(roped, false);
        ropedBase.single = true;
        slamBase = new Counting(slam);
        when(levels.getEffectiveLevel(any(), any())).thenReturn(3);

        final Set<SkillInteraction<?>> interactions = Set.of(blinkBase, backstabBase, thrownBase, piercingBase,
                ropedBase, slamBase);
        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(worn.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.copyOf(interactions)),
                List.of(AssassinOverrides.shadowstep(blink, levels, costs, mock(TeleportRules.class)),
                        AssassinOverrides.ambush(backstab, levels, costs),
                        GenericOverrides.multishot(SkillInteractions.of(interactions)),
                        GenericOverrides.pierce(SkillInteractions.of(interactions)),
                        GenericOverrides.chain(SkillInteractions.of(interactions)),
                        GenericOverrides.echo(SkillInteractions.of(interactions), echoes),
                        GenericOverrides.concentrated(SkillInteractions.of(interactions))));
        stats = TestOverrideStats.of(overrides);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Only the augmented player

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"shadowstep", "ambush", "multishot", "pierce", "chain", "echo", "concentrated"})
    @DisplayName("each override changes Alice's skill and Bob's, on the same singleton, is untouched")
    void onlyTheAugmentedPlayer(String id) {
        final SkillInteraction<?> base = baseFor(id);
        worn.put(alice.getUniqueId(), List.of(tier(id, 1)));

        final SkillInteractionBinding alices = overrides.override(alice, base.getSkill(), slot(base), base);
        assertNotNull(alices, id + " replaces the skill for Alice");
        assertSame(base.getSkill(), alices.getSkill());
        assertEquals(id, overrides.getWinner(alice, base.getSkill()).orElseThrow().augment().getId());

        assertNull(overrides.override(bob, base.getSkill(), slot(base), base), "Bob keeps the skill's own behaviour");
        assertTrue(overrides.getWinner(bob, base.getSkill()).isEmpty());
        for (SkillStat stat : SkillStat.values()) {
            assertTrue(stats.getModification(bob, base.getSkill(), stat).isNone(),
                    "Bob's " + stat + " is the skill's own");
        }
    }

    @Test
    @DisplayName("an override only claims skills it can change: Pierce skips a skill that already pierces everything")
    void onlyWhatItCanChange() {
        worn.put(alice.getUniqueId(), List.of(tier("pierce", 1)));
        assertNull(overrides.override(alice, piercing, SkillType.SWORD, piercingBase));
        assertTrue(overrides.getWinner(alice, piercing).isEmpty(), "so its lore can say it does nothing there");

        worn.put(alice.getUniqueId(), List.of(tier("multishot", 1)));
        assertNull(overrides.override(alice, slam, SkillType.AXE, slamBase), "Slam fires no projectiles");
        worn.put(alice.getUniqueId(), List.of(tier("shadowstep", 1)));
        assertNull(overrides.override(alice, slam, SkillType.AXE, slamBase), "Shadowstep rewrites Blink only");
    }

    @Test
    @DisplayName("Multishot skips a skill that allows no extra projectiles (Roped Arrow), which Pierce and Chain still change")
    void multishotSkipsSingleProjectileSkills() {
        worn.put(alice.getUniqueId(), List.of(tier("multishot", 1)));
        assertNull(overrides.override(alice, roped, SkillType.BOW, ropedBase));
        assertTrue(overrides.getWinner(alice, roped).isEmpty(), "so its lore can say it does nothing there");
        assertTrue(stats.getModification(alice, roped, SkillStat.COOLDOWN).isNone(), "nor raises its cooldown");
        // The same crystal still works on the bow's other projectile skills
        assertNotNull(overrides.override(alice, thrown, SkillType.SWORD, thrownBase));

        for (String id : List.of("pierce", "chain")) {
            worn.put(alice.getUniqueId(), List.of(tier(id, 1)));
            assertInstanceOf(ProjectileOverride.class, overrides.override(alice, roped, SkillType.BOW, ropedBase), id);
        }
    }

    // MARK: Skill-specific

    @Test
    @DisplayName("Shadowstep rewrites Blink with a +2 s cooldown, and drops Blink's De-Blink and suffocation handler")
    void shadowstep() {
        worn.put(alice.getUniqueId(), List.of(tier("shadowstep", 1)));
        final SkillInteractionBinding replaced = overrides.override(alice, blink, SkillType.AXE, blinkBase);

        assertInstanceOf(ShadowstepInteraction.class, replaced);
        assertTrue(replaced.createBackgroundNodes().isEmpty());
        assertEquals(SkillStatModification.flat(2), stats.getModification(alice, blink, SkillStat.COOLDOWN));
        assertTrue(stats.getModification(alice, blink, SkillStat.RANGE).isNone(), "the range is Blink's");
    }

    @Test
    @DisplayName("Ambush widens Backstab's arc to 180°")
    void ambush() {
        worn.put(alice.getUniqueId(), List.of(tier("ambush", 1)));
        assertEquals(180, assertInstanceOf(AmbushInteraction.class,
                overrides.override(alice, backstab, SkillType.PASSIVE_B, backstabBase)).getArc());
    }

    // MARK: Projectile augments

    @Test
    @DisplayName("Multishot: 3 projectiles in a 15° fan for 70% damage, one hit per target, cooldown ×1.2")
    void multishot() {
        worn.put(alice.getUniqueId(), List.of(tier("multishot", 1)));
        final ProjectileModifiers modifiers = change(thrownBase).apply(ProjectileModifiers.SINGLE);
        assertEquals(3, modifiers.count());
        assertEquals(15, modifiers.spread());
        assertEquals(0.7, modifiers.damageMultiplier(), 1.0E-9);
        assertNotNull(modifiers.sharedHits(), "the volley shares its hits");
        assertEquals(SkillStatModification.multiplier(1.2), stats.getModification(alice, thrown, SkillStat.COOLDOWN));

        // Fired for real: three directions, every blade carrying the same set of hits
        final List<ProjectileModifiers> carried = new ArrayList<>();
        thrownBase.launched = carried;
        thrownBase.fire(alice, 3, new InteractionContext(), new Vector(0, 0, 1), change(thrownBase));
        assertEquals(3, carried.size());
        assertSame(carried.get(0).sharedHits(), carried.get(2).sharedHits());
        assertNotSame(carried.get(0).sharedHits(), ProjectileModifiers.SINGLE.withSharedHits().sharedHits(),
                "each use starts with no hits");
    }

    @Test
    @DisplayName("Multishot on a skill that already fires several adds 2 more, over the wider of the two cones")
    void multishotOnAVolley() {
        worn.put(alice.getUniqueId(), List.of(tier("multishot", 1)));
        final ProjectileModifiers triShot = ProjectileModifiers.SINGLE.withCount(3).withSpread(30);
        final ProjectileModifiers modifiers = change(thrownBase).apply(triShot);
        assertEquals(5, modifiers.count());
        assertEquals(30, modifiers.spread());
    }

    @Test
    @DisplayName("Pierce passes through 2 more enemies, each pass at 80% damage")
    void pierce() {
        worn.put(alice.getUniqueId(), List.of(tier("pierce", 1)));
        final ProjectileModifiers modifiers = change(thrownBase).apply(ProjectileModifiers.SINGLE);
        assertEquals(2, modifiers.pierces());
        assertEquals(10, modifiers.hitDamage(10, 0));
        assertEquals(8, modifiers.hitDamage(10, 1), 1.0E-9);
    }

    @Test
    @DisplayName("Chain jumps 3 times within 6 blocks at 70% per jump")
    void chain() {
        worn.put(alice.getUniqueId(), List.of(tier("chain", 1)));
        final ProjectileModifiers modifiers = change(thrownBase).apply(ProjectileModifiers.SINGLE);
        assertEquals(3, modifiers.chains());
        assertEquals(6, modifiers.chainRange());
        assertEquals(0.7, modifiers.chainStrength());
    }

    // MARK: Echo

    @Test
    @DisplayName("Echo casts again after the delay, free, with damage, healing and duration at 60%; cooldown ×1.25")
    void echo() {
        worn.put(alice.getUniqueId(), List.of(tier("echo", 1)));
        final EchoInteraction<?> echo = assertInstanceOf(EchoInteraction.class,
                overrides.override(alice, slam, SkillType.AXE, slamBase));
        assertEquals(SkillStatModification.multiplier(1.25), stats.getModification(alice, slam, SkillStat.COOLDOWN));

        echo.start(alice, 3, new InteractionContext());
        assertEquals(1, slamBase.starts);
        assertEquals(1, scheduled.size());
        assertTrue(stats.getModification(alice, slam, SkillStat.DAMAGE).isNone(), "the first cast is full strength");

        slamBase.onStart = () -> {
            assertEquals(SkillStatModification.multiplier(0.6), stats.getModification(alice, slam, SkillStat.DAMAGE));
            assertEquals(SkillStatModification.multiplier(0.6), stats.getModification(alice, slam, SkillStat.DURATION));
            assertTrue(stats.getModification(bob, slam, SkillStat.DAMAGE).isNone(), "Bob's Slam meanwhile is full");
        };
        scheduled.removeFirst().run();
        assertEquals(2, slamBase.starts);
        assertTrue(scheduled.isEmpty(), "the echo doesn't echo");
        assertTrue(stats.getModification(alice, slam, SkillStat.DAMAGE).isNone());
    }

    @Test
    @DisplayName("Echo's strength holds for the work its recast leaves for later, and only for that work")
    void echoDeferredWork() {
        worn.put(alice.getUniqueId(), List.of(tier("echo", 1)));
        final EchoInteraction<?> echo = assertInstanceOf(EchoInteraction.class,
                overrides.override(alice, slam, SkillType.AXE, slamBase));
        // Like Fissure, each cast hits on a later tick, reading its damage then
        final List<Runnable> later = new ArrayList<>();
        final List<SkillStatModification> hits = new ArrayList<>();
        slamBase.onStart = () -> later.add(CastScope.carry(
                () -> hits.add(stats.getModification(alice, slam, SkillStat.DAMAGE))));

        echo.start(alice, 3, new InteractionContext());
        scheduled.removeFirst().run();
        assertEquals(2, later.size());
        assertTrue(stats.getModification(alice, slam, SkillStat.DAMAGE).isNone(), "the recast is over");

        later.forEach(Runnable::run);
        assertTrue(hits.get(0).isNone(), "the first cast's hit is full strength");
        assertEquals(SkillStatModification.multiplier(0.6), hits.get(1), "the echo's hit is at 60%");
        assertTrue(stats.getModification(alice, slam, SkillStat.DAMAGE).isNone());
    }

    @Test
    @DisplayName("an override whose replacement declines the skill's own behaviour lends it none of its numbers")
    void declinedOverrideHasNoNumbers() {
        // Multishot claims Thrown by the projectile behaviour it was given, but Thrown's own here fires nothing
        final Counting own = new Counting(thrown);
        final AugmentSkillOverrides declining = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(worn.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(own)),
                List.of(GenericOverrides.multishot(SkillInteractions.of(Set.of(thrownBase))),
                        GenericOverrides.echo(SkillInteractions.of(Set.of(own)), echoes)));
        final OverrideStatModifier declinedStats = TestOverrideStats.of(declining);

        // Multishot is found first, but Echo is what runs, so its numbers are the ones that apply
        worn.put(alice.getUniqueId(), List.of(tier("multishot", 1), tier("echo", 1)));
        assertInstanceOf(EchoInteraction.class, declining.override(alice, thrown, SkillType.SWORD, own));
        assertEquals("echo", declining.getWinner(alice, thrown).orElseThrow().augment().getId());
        assertEquals(SkillStatModification.multiplier(1.25),
                declinedStats.getModification(alice, thrown, SkillStat.COOLDOWN));

        worn.put(alice.getUniqueId(), List.of(tier("multishot", 1)));
        assertNull(declining.override(alice, thrown, SkillType.SWORD, own));
        assertTrue(declining.getApplied(alice, thrown).isEmpty());
        assertTrue(declinedStats.getModification(alice, thrown, SkillStat.COOLDOWN).isNone());
    }

    @Test
    @DisplayName("Echo on a projectile skill fires again where it was first aimed, its projectiles at 60% damage")
    void echoProjectile() {
        worn.put(alice.getUniqueId(), List.of(tier("echo", 1)));
        final EchoInteraction<?> echo = assertInstanceOf(EchoInteraction.class,
                overrides.override(alice, thrown, SkillType.SWORD, thrownBase));
        final List<ProjectileModifiers> carried = new ArrayList<>();
        thrownBase.launched = carried;
        alice.getLocation().setDirection(new Vector(1, 0, 0));
        thrownBase.aimed = new Vector(1, 0, 0);

        echo.start(alice, 3, new InteractionContext());
        thrownBase.aimed = new Vector(0, 0, 1);
        scheduled.removeFirst().run();

        assertEquals(2, carried.size());
        assertEquals(1, carried.get(0).damageMultiplier());
        assertEquals(0.6, carried.get(1).damageMultiplier(), 1.0E-9);
        assertEquals(new Vector(1, 0, 0), thrownBase.directions.get(1), "the echo keeps the first aim");
    }

    @Test
    @DisplayName("Echo skips the recast if the caster no longer has the skill, or left")
    void echoSkipped() {
        worn.put(alice.getUniqueId(), List.of(tier("echo", 1)));
        final EchoInteraction<?> echo = assertInstanceOf(EchoInteraction.class,
                overrides.override(alice, slam, SkillType.AXE, slamBase));

        echo.start(alice, 3, new InteractionContext());
        when(levels.getEffectiveLevel(alice, slam)).thenReturn(0);
        scheduled.removeFirst().run();
        assertEquals(1, slamBase.starts);

        when(levels.getEffectiveLevel(alice, slam)).thenReturn(3);
        echo.start(alice, 3, new InteractionContext());
        alice.disconnect();
        scheduled.removeFirst().run();
        assertEquals(2, slamBase.starts);
    }

    // MARK: Concentrated

    @Test
    @DisplayName("Concentrated: radius ×0.65, damage and healing +45%, behaviour otherwise the skill's")
    void concentrated() {
        worn.put(alice.getUniqueId(), List.of(tier("concentrated", 1)));
        final ConcentratedInteraction<?> concentrated = assertInstanceOf(ConcentratedInteraction.class,
                overrides.override(alice, slam, SkillType.AXE, slamBase));
        assertSame(slamBase, concentrated.getBase());
        assertEquals(SkillStatModification.multiplier(0.65), stats.getModification(alice, slam, SkillStat.RADIUS));
        assertEquals(1.45, stats.getModification(alice, slam, SkillStat.DAMAGE).multiplier(), 1.0E-9);
        assertEquals(1.45, stats.getModification(alice, slam, SkillStat.HEALING).multiplier(), 1.0E-9);
        assertTrue(stats.getModification(alice, slam, SkillStat.COOLDOWN).isNone());
    }

    // MARK: Helpers

    private java.util.function.UnaryOperator<ProjectileModifiers> change(Volley base) {
        final SkillInteractionBinding replaced = overrides.override(alice, base.getSkill(), SkillType.SWORD, base);
        return assertInstanceOf(ProjectileOverride.class, replaced).getChange();
    }

    private SkillInteraction<?> baseFor(String id) {
        return switch (id) {
            case "shadowstep" -> blinkBase;
            case "ambush" -> backstabBase;
            case "multishot", "pierce", "chain" -> thrownBase;
            default -> slamBase;
        };
    }

    private static SkillType slot(SkillInteraction<?> base) {
        return base.getSkill().getType();
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class));
    }

    private static <S extends Skill> S skill(Class<S> type, String name, SkillType slot) {
        final S skill = mock(type);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(slot);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.stat(any(), any(), anyDouble())).thenAnswer(call -> call.getArgument(2));
        return skill;
    }

    private static void assertNotSame(Object unexpected, Object actual, String message) {
        org.junit.jupiter.api.Assertions.assertNotSame(unexpected, actual, message);
    }

    /** A skill's own behaviour that counts its starts. */
    private final class Counting extends SkillInteraction<Skill> {

        private int starts;
        private Runnable onStart = () -> {
        };

        private Counting(Skill skill) {
            super(skill, InteractionInputs.RIGHT_CLICK, BehaviourAugmentsTest.this.levels, BehaviourAugmentsTest.this.costs);
        }

        @SuppressWarnings("unchecked")
        private <S extends Skill> SkillInteraction<S> as() {
            return (SkillInteraction<S>) (SkillInteraction<?>) this;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            starts++;
            onStart.run();
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** A projectile skill on the shared launch path that records what it launches. */
    private final class Volley extends ProjectileSkillInteraction<Skill, ProjectileModifiers> {

        private final boolean piercesAll;
        private boolean single;
        private List<ProjectileModifiers> launched = new ArrayList<>();
        private final List<Vector> directions = new ArrayList<>();
        private Vector aimed = new Vector(0, 0, 1);

        private Volley(Skill skill, boolean piercesAll) {
            super(skill, InteractionInputs.RIGHT_CLICK, BehaviourAugmentsTest.this.levels, BehaviourAugmentsTest.this.costs);
            this.piercesAll = piercesAll;
        }

        @Override
        public boolean piercesEveryTarget() {
            return piercesAll;
        }

        @Override
        public boolean allowsExtraProjectiles() {
            return !single;
        }

        @Override
        public @NotNull Vector aim(@NotNull Player player) {
            return aimed;
        }

        @Override
        public @Nullable ProjectileModifiers launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                    @NotNull ProjectileModifiers modifiers) {
            launched.add(modifiers);
            directions.add(direction);
            return modifiers;
        }
    }
}
