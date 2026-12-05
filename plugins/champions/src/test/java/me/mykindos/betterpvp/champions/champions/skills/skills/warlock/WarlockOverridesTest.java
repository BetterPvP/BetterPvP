package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodPactInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Bloodshed;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodshedInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.CrimsonTideInteraction;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The Warlock's behaviour overrides (CLANS-228): Crimson Tide rewrites Blood Sphere, Blood Pact rewrites Bloodshed,
 * only for the player holding the crystal, and swapping the crystal swaps the behaviour cleanly.
 */
@DisplayName("Warlock behaviour overrides")
class WarlockOverridesTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private PlayerMock alice;
    private PlayerMock bob;
    private Bloodshed bloodshed;
    private BloodSphere bloodSphere;
    private BloodshedInteraction bloodshedBase;
    private BloodSphereInteraction bloodSphereBase;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        final ActorStateStore state = InteractionRuns.state();

        bloodshed = mock(Bloodshed.class);
        bloodSphere = mock(BloodSphere.class);
        when(bloodshed.getName()).thenReturn("Bloodshed");
        when(bloodSphere.getName()).thenReturn("Blood Sphere");
        bloodshedBase = mock(BloodshedInteraction.class);
        when(bloodshedBase.getSkill()).thenReturn(bloodshed);
        bloodSphereBase = mock(BloodSphereInteraction.class);
        when(bloodSphereBase.getSkill()).thenReturn(bloodSphere);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(bloodshedBase, bloodSphereBase)),
                List.of(WarlockOverrides.crimsonTide(bloodSphereBase, own -> new CrimsonTideInteraction(own, levels,
                                costs, state, mock(ClientManager.class, RETURNS_DEEP_STUBS))),
                        WarlockOverrides.bloodPact(bloodshedBase, (own, share) -> new BloodPactInteraction(own, levels,
                                costs, mock(DamageEventProcessor.class), share))));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Crimson Tide replaces Alice's Blood Sphere, with its steering tick; Bob keeps Blood Sphere")
    void crimsonTideOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("crimson-tide", 1)));

        final CrimsonTideInteraction tide = assertInstanceOf(CrimsonTideInteraction.class,
                overrides.override(alice, bloodSphere, SkillType.SWORD, bloodSphereBase));
        assertSame(bloodSphere, tide.getSkill());
        assertEquals(1, tide.getBackground().size(), "the steering tick");
        assertNull(overrides.override(bob, bloodSphere, SkillType.SWORD, bloodSphereBase));
    }

    @Test
    @DisplayName("Blood Pact replaces Alice's Bloodshed, sharing 75% of the health as damage; Bob keeps Bloodshed")
    void bloodPactOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("blood-pact", 1)));
        final BloodPactInteraction pact = assertInstanceOf(BloodPactInteraction.class,
                overrides.override(alice, bloodshed, SkillType.AXE, bloodshedBase));
        assertSame(bloodshed, pact.getSkill());
        assertEquals(0.75, pact.getDamageShare(), 1e-9);
        assertNull(overrides.override(bob, bloodshed, SkillType.AXE, bloodshedBase));
    }

    @Test
    @DisplayName("each override only rewrites its own skill")
    void ownSkillOnly() {
        held.put(alice.getUniqueId(), List.of(tier("blood-pact", 1)));
        assertNull(overrides.override(alice, bloodSphere, SkillType.SWORD, bloodSphereBase));
        held.put(alice.getUniqueId(), List.of(tier("crimson-tide", 1)));
        assertNull(overrides.override(alice, bloodshed, SkillType.AXE, bloodshedBase));
    }

    @Test
    @DisplayName("the same crystal, or another copy of it, keeps the same node; no crystal swaps it back")
    void cleanSwitchOver() {
        held.put(alice.getUniqueId(), List.of(tier("blood-pact", 1)));
        final SkillInteractionBinding first = overrides.override(alice, bloodshed, SkillType.AXE, bloodshedBase);
        assertSame(first, overrides.override(alice, bloodshed, SkillType.AXE, bloodshedBase));

        held.put(alice.getUniqueId(), List.of(tier("blood-pact", 1)));
        assertSame(first, overrides.override(alice, bloodshed, SkillType.AXE, bloodshedBase));

        held.remove(alice.getUniqueId());
        assertNull(overrides.override(alice, bloodshed, SkillType.AXE, bloodshedBase),
                "without the crystal Alice is back on Bloodshed");
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, items);
    }
}
