package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrier;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrierInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Clone;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.CloneInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.MartyrInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TwinShadeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.ChainOfSoulsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBonds;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBondsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.HemorrhageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Leech;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.LeechInteraction;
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
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The Warlock's third-wave overrides (CLANS-304) are bound to their skills and apply to the crystal holder only:
 * Hemorrhage rewrites Leech, Martyr Blood Barrier, Twin Shade Clone (with 2 charges) and Chain of Souls Soul Bonds.
 */
@DisplayName("Warlock third-wave overrides")
class WarlockThirdWaveTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final SkillCharges charges = mock(SkillCharges.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private PlayerMock alice;
    private PlayerMock bob;
    private LeechInteraction leech;
    private BloodBarrierInteraction barrier;
    private CloneInteraction clone;
    private SoulBondsInteraction soulBonds;
    private AugmentSkillOverrides overrides;
    private SkillStatService stats;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        // Deep stubs, so the hit Hemorrhage asks Leech for is a stand-in
        leech = interaction(mock(LeechInteraction.class, RETURNS_DEEP_STUBS),
                skill(Leech.class, "Leech", SkillType.SWORD));
        barrier = interaction(mock(BloodBarrierInteraction.class),
                skill(BloodBarrier.class, "Blood Barrier", SkillType.AXE));
        clone = interaction(mock(CloneInteraction.class), skill(Clone.class, "Clone", SkillType.AXE));
        soulBonds = interaction(mock(SoulBondsInteraction.class),
                skill(SoulBonds.class, "Soul Bonds", SkillType.PASSIVE_A));

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(leech, barrier, clone, soulBonds)),
                List.of(WarlockOverrides.hemorrhage(leech),
                        WarlockOverrides.martyr(barrier),
                        WarlockOverrides.twinShade(clone,
                                (own, maxClones) -> new TwinShadeInteraction(own, charges, maxClones)),
                        WarlockOverrides.chainOfSouls(soulBonds)));
        stats = new SkillStatService(Set.of(TestOverrideStats.of(overrides)), SkillStatFloors::defaults);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Hemorrhage rewrites Alice's Leech, chaining on within 4 blocks; Bob keeps Leech")
    void hemorrhage() {
        held.put(alice.getUniqueId(), List.of(tier("hemorrhage")));

        final HemorrhageInteraction hemorrhage = assertInstanceOf(HemorrhageInteraction.class,
                overrides.override(alice, leech.getSkill(), SkillType.SWORD, leech));
        assertSame(leech.getSkill(), hemorrhage.getSkill());
        assertEquals(4.0, hemorrhage.getHopRange(), 1e-9);
        assertEquals(1, hemorrhage.getBackground().size(), "the prepared hit");
        assertNull(overrides.override(bob, leech.getSkill(), SkillType.SWORD, leech));
    }

    @Test
    @DisplayName("Martyr rewrites Alice's Blood Barrier; Bob keeps Blood Barrier")
    void martyr() {
        held.put(alice.getUniqueId(), List.of(tier("martyr")));

        final MartyrInteraction martyr = assertInstanceOf(MartyrInteraction.class,
                overrides.override(alice, barrier.getSkill(), SkillType.AXE, barrier));
        assertSame(barrier, martyr.getBase());
        assertNull(overrides.override(bob, barrier.getSkill(), SkillType.AXE, barrier));
    }

    @Test
    @DisplayName("Twin Shade gives Alice's Clone 2 charges and 2 clones at once; Bob keeps one of each")
    void twinShade() {
        held.put(alice.getUniqueId(), List.of(tier("twin-shade")));

        final TwinShadeInteraction twin = assertInstanceOf(TwinShadeInteraction.class,
                overrides.override(alice, clone.getSkill(), SkillType.AXE, clone));
        assertInstanceOf(ChargesInteraction.class, twin, "each use is paid with a charge");
        assertEquals(2, twin.getMaxClones());
        assertEquals(2, stats.apply(alice, clone.getSkill(), SkillStat.CHARGES, 1));
        assertNull(overrides.override(bob, clone.getSkill(), SkillType.AXE, clone));
        assertEquals(1, stats.apply(bob, clone.getSkill(), SkillStat.CHARGES, 1));
    }

    @Test
    @DisplayName("Chain of Souls rewrites Alice's Soul Bonds to feed 2 allies a pulse; Bob keeps Soul Bonds")
    void chainOfSouls() {
        held.put(alice.getUniqueId(), List.of(tier("chain-of-souls")));

        final ChainOfSoulsInteraction chain = assertInstanceOf(ChainOfSoulsInteraction.class,
                overrides.override(alice, soulBonds.getSkill(), SkillType.PASSIVE_A, soulBonds));
        assertEquals(2, chain.getLinks());
        assertNull(overrides.override(bob, soulBonds.getSkill(), SkillType.PASSIVE_A, soulBonds));
    }

    @Test
    @DisplayName("each crystal only rewrites its own skill")
    void ownSkillOnly() {
        held.put(alice.getUniqueId(), List.of(tier("twin-shade")));
        assertNull(overrides.override(alice, barrier.getSkill(), SkillType.AXE, barrier));
        held.put(alice.getUniqueId(), List.of(tier("martyr")));
        assertNull(overrides.override(alice, clone.getSkill(), SkillType.AXE, clone));
        assertNull(overrides.override(alice, leech.getSkill(), SkillType.SWORD, leech));
    }

    private SkillAugmentTier tier(String id) {
        return new SkillAugmentTier(catalogue.get(id), 1, items);
    }

    private static <S extends Skill> S skill(Class<S> type, String name, SkillType slot) {
        final S skill = mock(type);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(slot);
        when(skill.getClassType()).thenReturn(Role.WARLOCK);
        return skill;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private <I extends SkillInteraction> I interaction(I interaction, Skill skill) {
        when(interaction.getSkill()).thenReturn(skill);
        when(interaction.getTrigger()).thenReturn(InteractionInputs.RIGHT_CLICK);
        when(interaction.getLevels()).thenReturn(levels);
        when(interaction.getCosts()).thenReturn(costs);
        return interaction;
    }
}
