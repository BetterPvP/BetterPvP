package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.AssassinAxeInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.LeapInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.SpringheelInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.AssassinPassiveInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.RecallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.AssassinSwordInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.FrenzyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Slash;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SlashInteraction;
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
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Assassin's second-wave augments (CLANS-299), through the real {@link AugmentSkillOverrides} and
 * {@link OverrideStatModifier}: each changes the skill for the player holding the crystal (Alice), and Bob, on the
 * same skill singleton without it, keeps the skill's own behaviour and numbers.
 */
@DisplayName("Assassin second-wave augments")
class AssassinAugmentsTest {

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final SkillCooldowns cooldowns = mock(SkillCooldowns.class);
    private final SkillCharges charges = mock(SkillCharges.class);

    private final Sever sever = skill(Sever.class, "Sever", SkillType.SWORD);
    private final Slash slash = skill(Slash.class, "Slash", SkillType.SWORD);
    private final Leap leap = skill(Leap.class, "Leap", SkillType.AXE);
    private final Recall recall = skill(Recall.class, "Recall", SkillType.PASSIVE_A);
    private final SmokeBomb smokeBomb = skill(SmokeBomb.class, "Smoke Bomb", SkillType.PASSIVE_A);

    private SkillInteraction<Sever> severBase;
    private SlashInteraction slashBase;
    private LeapInteraction leapBase;
    private RecallInteraction recallBase;
    private SmokeBombInteraction smokeBombBase;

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
        when(levels.getEffectiveLevel(any(), any())).thenReturn(3);

        severBase = new Counting<>(sever, true);
        slashBase = AssassinSwordInteractions.slash(slash, levels, costs, mock(CooldownManager.class));
        leapBase = AssassinAxeInteractions.leap(leap, levels, costs);
        recallBase = AssassinPassiveInteractions.recall(recall, levels, costs);
        smokeBombBase = AssassinPassiveInteractions.smokeBomb(smokeBomb, levels, costs);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(worn.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(severBase, slashBase, leapBase, recallBase, smokeBombBase)),
                List.of(AssassinOverrides.twinEdge(own -> new ChargesInteraction<>(own, charges)),
                        AssassinOverrides.frenzy(slashBase),
                        AssassinOverrides.bounding(own -> new ChargesInteraction<>(own, charges)),
                        AssassinOverrides.springheel(leapBase),
                        AssassinOverrides.secondChance(own -> new ChargesInteraction<>(own, charges)),
                        AssassinOverrides.rewind(recallBase, own -> new AxeReadyInteraction<>(own, cooldowns)),
                        AssassinOverrides.vanishingAct(smokeBombBase,
                                own -> new AxeReadyInteraction<>(own, cooldowns))));
        stats = TestOverrideStats.of(overrides);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Only the holder

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"twin-edge", "frenzy", "bounding", "springheel", "second-chance", "rewind",
            "vanishing-act"})
    @DisplayName("each crystal changes Alice's skill, single-tier, and Bob's, on the same singleton, is untouched")
    void onlyTheHolder(String id) {
        final SkillInteraction<?> base = baseFor(id);
        worn.put(alice.getUniqueId(), List.of(tier(id)));
        assertEquals(1, catalogue.get(id).getTiers());

        final SkillInteractionBinding alices = overrides.override(alice, base.getSkill(), slot(base), base);
        assertNotNull(alices, id + " replaces the skill for Alice");
        assertSame(base.getSkill(), alices.getSkill());
        assertEquals(id, overrides.getWinner(alice, base.getSkill()).orElseThrow().augment().getId());

        assertNull(overrides.override(bob, base.getSkill(), slot(base), base), "Bob keeps the skill's own behaviour");
        for (SkillStat stat : SkillStat.values()) {
            assertTrue(stats.getModification(bob, base.getSkill(), stat).isNone(),
                    "Bob's " + stat + " is the skill's own");
        }
    }

    // MARK: Charges

    @Test
    @DisplayName("Twin Edge: Sever holds 2 charges (Legendary)")
    void twinEdge() {
        assertCharges("twin-edge", sever, severBase, 2);
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("twin-edge").rarity(1));
    }

    @Test
    @DisplayName("Bounding: Leap holds 3 charges (Legendary)")
    void bounding() {
        assertCharges("bounding", leap, leapBase, 3);
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("bounding").rarity(1));
    }

    @Test
    @DisplayName("Second Chance: Recall holds 2 charges, so it can be used twice before its cooldown (Legendary)")
    void secondChance() {
        assertCharges("second-chance", recall, recallBase, 2);
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("second-chance").rarity(1));
    }

    // MARK: Skill rewrites

    @Test
    @DisplayName("Frenzy: Slash with its own cooldown cut on any damage dealt (Legendary)")
    void frenzy() {
        worn.put(alice.getUniqueId(), List.of(tier("frenzy")));
        final FrenzyInteraction replaced = assertInstanceOf(FrenzyInteraction.class,
                overrides.override(alice, slash, SkillType.SWORD, slashBase));
        assertSame(slashBase, replaced.getBase());
        assertEquals(1, replaced.createBackgroundNodes().size(), "one cooldown cut, in place of Slash's");
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("frenzy").rarity(1));
    }

    @Test
    @DisplayName("Springheel: Leap launches 50% faster (Legendary)")
    void springheel() {
        worn.put(alice.getUniqueId(), List.of(tier("springheel")));
        final SpringheelInteraction replaced = assertInstanceOf(SpringheelInteraction.class,
                overrides.override(alice, leap, SkillType.AXE, leapBase));
        assertEquals(1.5, replaced.getStrength(), 1.0E-9);
        assertTrue(stats.getModification(alice, leap, SkillStat.COOLDOWN).isNone(), "the cooldown is Leap's");
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("springheel").rarity(1));
    }

    // MARK: Axe ready

    @Test
    @DisplayName("Rewind: Recall makes the axe skill ready (Mythical)")
    void rewind() {
        worn.put(alice.getUniqueId(), List.of(tier("rewind")));
        final AxeReadyInteraction<?> replaced = assertInstanceOf(AxeReadyInteraction.class,
                overrides.override(alice, recall, SkillType.PASSIVE_A, recallBase));
        assertSame(recallBase, replaced.getBase());
        assertEquals(ItemRarity.MYTHICAL, catalogue.get("rewind").rarity(1));
    }

    @Test
    @DisplayName("Vanishing Act: Smoke Bomb makes the axe skill ready (Mythical)")
    void vanishingAct() {
        worn.put(alice.getUniqueId(), List.of(tier("vanishing-act")));
        final AxeReadyInteraction<?> replaced = assertInstanceOf(AxeReadyInteraction.class,
                overrides.override(alice, smokeBomb, SkillType.PASSIVE_A, smokeBombBase));
        assertSame(smokeBombBase, replaced.getBase());
        assertEquals(ItemRarity.MYTHICAL, catalogue.get("vanishing-act").rarity(1));
    }

    @Test
    @DisplayName("making the axe skill ready: after the skill's own use, for the user only, and not when it fails")
    void axeReady() {
        final Counting<Recall> used = new Counting<>(recall, true);
        final AxeReadyInteraction<Recall> ready = new AxeReadyInteraction<>(used, cooldowns);
        assertTrue(ready.start(alice, 3, new InteractionContext()).isSuccess());
        assertEquals(1, used.starts);
        verify(cooldowns).makeReady(alice, SkillType.AXE);
        verify(cooldowns, never()).makeReady(bob, SkillType.AXE);

        final Counting<Recall> failed = new Counting<>(recall, false);
        new AxeReadyInteraction<>(failed, cooldowns).start(bob, 3, new InteractionContext());
        assertEquals(1, failed.starts);
        verify(cooldowns, never()).makeReady(bob, SkillType.AXE);
    }

    // MARK: Helpers

    private void assertCharges(String id, Skill skill, SkillInteraction<?> base, int expected) {
        worn.put(alice.getUniqueId(), List.of(tier(id)));
        final ChargesInteraction<?> replaced = assertInstanceOf(ChargesInteraction.class,
                overrides.override(alice, skill, skill.getType(), base));
        assertSame(base, replaced.getBase(), "the skill's own behaviour, paid with charges");
        assertEquals(SkillStatModification.flat(expected - 1), stats.getModification(alice, skill, SkillStat.CHARGES));
    }

    private SkillInteraction<?> baseFor(String id) {
        return switch (id) {
            case "twin-edge" -> severBase;
            case "frenzy" -> slashBase;
            case "bounding", "springheel" -> leapBase;
            case "second-chance", "rewind" -> recallBase;
            default -> smokeBombBase;
        };
    }

    private static SkillType slot(SkillInteraction<?> base) {
        return base.getSkill().getType();
    }

    private SkillAugmentTier tier(String id) {
        return new SkillAugmentTier(catalogue.get(id), 1, mock(AugmentItemTypes.class));
    }

    private static <S extends Skill> S skill(Class<S> type, String name, SkillType slot) {
        final S skill = mock(type);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(slot);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.stat(any(), any(), anyDouble())).thenAnswer(call -> call.getArgument(2));
        return skill;
    }

    /** A skill's own behaviour that counts its starts, and succeeds or fails. */
    private final class Counting<S extends Skill> extends SkillInteraction<S> {

        private final boolean succeeds;
        private int starts;

        private Counting(S skill, boolean succeeds) {
            super(skill, InteractionInputs.RIGHT_CLICK, AssassinAugmentsTest.this.levels, AssassinAugmentsTest.this.costs);
            this.succeeds = succeeds;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            starts++;
            return succeeds ? InteractionResult.Success.ADVANCE : new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
    }
}
