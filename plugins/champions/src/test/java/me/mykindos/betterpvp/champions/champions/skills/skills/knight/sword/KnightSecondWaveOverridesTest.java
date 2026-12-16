package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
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
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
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
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Knight's second wave of overrides (CLANS-300): Shockwave adds a wave to Hilt Smash, Overcharge raises the charge
 * cap of Swordsmanship or Deflection, each only for the player with the crystal.
 */
@DisplayName("Knight second-wave overrides")
class KnightSecondWaveOverridesTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private HiltSmash hiltSmash;
    private HiltSmashInteraction hiltSmashBase;
    private Swordsmanship swordsmanship;
    private Deflection deflection;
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
        hiltSmash = new HiltSmash(champions, mock(ChampionsManager.class));
        hiltSmash.loadConfig();
        hiltSmashBase = new HiltSmashInteraction(hiltSmash, levels, costs, damage, mock(EffectManager.class),
                InteractionRuns.state(), mock(InteractionExecutor.class), mock(ActiveInteractionTracker.class),
                () -> mock(SkillChainProvider.class));
        swordsmanship = passive(Swordsmanship.class, "Swordsmanship");
        deflection = passive(Deflection.class, "Deflection");

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(hiltSmashBase)),
                List.of(KnightOverrides.shockwave(hiltSmashBase,
                        (own, radius, share) -> new ShockwaveInteraction(own, damage, radius, share)),
                        KnightOverrides.overcharge()));
        final OverrideStatModifier modifier = TestOverrideStats.of(overrides);
        stats = new SkillStatService(Set.of(modifier), SkillStatFloors::defaults);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    // MARK: Shockwave

    @Test
    @DisplayName("Shockwave is a Legendary that wraps Alice's Hilt Smash with a 3-block wave at 50%; Bob keeps Hilt Smash")
    void shockwaveOnlyForAlice() {
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("shockwave").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("shockwave")));

        final ShockwaveInteraction shockwave = assertInstanceOf(ShockwaveInteraction.class,
                overrides.override(alice, hiltSmash, SkillType.SWORD, hiltSmashBase));
        assertSame(hiltSmash, shockwave.getSkill());
        assertSame(hiltSmashBase, shockwave.getBase());
        assertEquals(3, shockwave.getRadius(), 1e-9);
        assertEquals(0.5, shockwave.getDamageShare(), 1e-9);
        assertNull(overrides.override(bob, hiltSmash, SkillType.SWORD, hiltSmashBase));
    }

    @Test
    @DisplayName("the wave hits the other enemies around the one smashed, at half damage, and knocks them away")
    void shockwaveHitsTheOthers() {
        held.put(alice.getUniqueId(), List.of(tier("shockwave")));
        final ShockwaveInteraction shockwave = (ShockwaveInteraction) overrides.override(alice, hiltSmash,
                SkillType.SWORD, hiltSmashBase);
        final World world = alice.getWorld();
        alice.teleport(new Location(world, 0.5, 100, 0.5));
        final PlayerMock centre = server.addPlayer("Centre");
        centre.teleport(new Location(world, 2.5, 100, 0.5));
        final PlayerMock near = server.addPlayer("Near");
        near.teleport(new Location(world, 4.5, 100, 0.5));

        // The enemies around the one smashed, as the nearby lookup finds them (it includes the centre)
        final List<LivingEntity> hit = shockwave.wave(alice, 1, centre, List.of(centre, near));

        assertEquals(List.of(near), hit);
        assertTrue(near.getVelocity().getX() > 0, "knocked away from the one smashed");
        final ArgumentCaptor<DamageEvent> events = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage).processDamageEvent(events.capture());
        assertSame(near, events.getValue().getDamagee());
        assertSame(alice, events.getValue().getDamager());
        assertEquals(hiltSmash.getDamage(1) * 0.5, events.getValue().getDamage(), 1e-9);
    }

    // MARK: Overcharge

    @Test
    @DisplayName("Overcharge is one Legendary crystal for Swordsmanship or Deflection: +1 charge cap for Alice only")
    void overchargeRaisesEitherCap() {
        final SkillAugment overcharge = catalogue.get("overcharge");
        assertEquals(ItemRarity.LEGENDARY, overcharge.rarity(1));
        assertTrue(overcharge.appliesTo(swordsmanship));
        assertTrue(overcharge.appliesTo(deflection));
        held.put(alice.getUniqueId(), List.of(tier("overcharge")));

        for (Skill passive : List.of(swordsmanship, deflection)) {
            final SkillInteraction<?> base = mock(SkillInteraction.class);
            when(base.getSkill()).thenAnswer(invocation -> passive);
            assertSame(base, overrides.override(alice, passive, SkillType.PASSIVE_A, base), passive.getName());
            assertEquals(4, stats.apply(alice, passive, SkillStat.CHARGES, 3), passive.getName());
            assertEquals(3, stats.apply(bob, passive, SkillStat.CHARGES, 3), passive.getName());
        }
    }

    private static <S extends Skill> S passive(Class<S> type, String name) {
        final S skill = mock(type, RETURNS_DEEP_STUBS);
        when(skill.getName()).thenReturn(name);
        when(skill.getClassType()).thenReturn(Role.KNIGHT);
        when(skill.getType()).thenReturn(SkillType.PASSIVE_A);
        return skill;
    }

    private SkillAugmentTier tier(String id) {
        return new SkillAugmentTier(catalogue.get(id), 1, items);
    }
}
