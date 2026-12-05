package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerOverrides;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Item;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The Ranger's behaviour overrides (CLANS-228): Cluster Bomb rewrites Explosive Arrow, Wildfire rewrites Napalm Arrow,
 * only for the player holding the crystal, and swapping the crystal swaps the behaviour cleanly.
 */
@DisplayName("Ranger behaviour overrides")
class RangerOverridesTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final PreparedArrows arrows = mock(PreparedArrows.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private ExplosiveArrowInteraction explosiveArrow;
    private NapalmArrowInteraction napalmArrow;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class);
        final ExplosiveArrow explosive = new ExplosiveArrow(champions, manager);
        explosive.loadConfig();
        final NapalmArrow napalm = new NapalmArrow(champions, manager);
        napalm.loadConfig();
        explosiveArrow = mock(ExplosiveArrowInteraction.class);
        when(explosiveArrow.getSkill()).thenReturn(explosive);
        napalmArrow = mock(NapalmArrowInteraction.class);
        when(napalmArrow.getSkill()).thenReturn(napalm);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(explosiveArrow, napalmArrow)),
                List.of(RangerOverrides.clusterBomb(explosiveArrow, (own, bomblets, delay, share, radius) ->
                                new ClusterBombInteraction(own, levels, costs, arrows, champions, damage, bomblets,
                                        delay, share, radius)),
                        RangerOverrides.wildfire(napalmArrow, (own, growth, max) -> new WildfireInteraction(own,
                                levels, costs, arrows, champions, manager, damage, growth, max))));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Cluster Bomb replaces Alice's Explosive Arrow: 4 bomblets after 0.5 s at 40% damage and half radius")
    void clusterBombOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("cluster-bomb", 1)));

        final ClusterBombInteraction clusterBomb = assertInstanceOf(ClusterBombInteraction.class,
                overrides.override(alice, explosiveArrow.getSkill(), SkillType.BOW, explosiveArrow));
        assertSame(explosiveArrow.getSkill(), clusterBomb.getSkill());
        assertEquals(4, clusterBomb.getBomblets());
        assertEquals(0.5, clusterBomb.getDelaySeconds(), 1e-9);
        assertEquals(0.40, clusterBomb.getDamageShare(), 1e-9);
        assertEquals(0.5, clusterBomb.getRadiusMultiplier(), 1e-9);
    }

    @Test
    @DisplayName("Bob, without the crystal, keeps Explosive Arrow and Napalm Arrow")
    void bobIsUnaffected() {
        held.put(alice.getUniqueId(), List.of(tier("cluster-bomb", 1)));

        assertNull(overrides.override(bob, explosiveArrow.getSkill(), SkillType.BOW, explosiveArrow));
        assertNull(overrides.override(bob, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));
    }

    @Test
    @DisplayName("Wildfire replaces Alice's Napalm Arrow, growing 1 block a second up to 4 blocks")
    void wildfireOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("wildfire", 1)));
        final WildfireInteraction wildfire = assertInstanceOf(WildfireInteraction.class,
                overrides.override(alice, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));
        assertEquals(1.0, wildfire.getGrowthPerSecond(), 1e-9);
        assertEquals(4.0, wildfire.getMaxGrowth(), 1e-9);
        assertNull(overrides.override(bob, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));
    }

    @Test
    @DisplayName("each override only rewrites its own skill")
    void ownSkillOnly() {
        held.put(alice.getUniqueId(), List.of(tier("wildfire", 1)));
        assertNull(overrides.override(alice, explosiveArrow.getSkill(), SkillType.BOW, explosiveArrow));
        held.put(alice.getUniqueId(), List.of(tier("cluster-bomb", 1)));
        assertNull(overrides.override(alice, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));
    }

    @Test
    @DisplayName("the same crystal, or another copy of it, keeps the same node; no crystal swaps it back")
    void cleanSwitchOver() {
        held.put(alice.getUniqueId(), List.of(tier("wildfire", 1)));
        final SkillInteractionBinding first = overrides.override(alice, napalmArrow.getSkill(), SkillType.BOW, napalmArrow);
        assertSame(first, overrides.override(alice, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));

        held.put(alice.getUniqueId(), List.of(tier("wildfire", 1)));
        assertSame(first, overrides.override(alice, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));

        held.remove(alice.getUniqueId());
        assertNull(overrides.override(alice, napalmArrow.getSkill(), SkillType.BOW, napalmArrow));
    }

    @Test
    @DisplayName("the bomblets land evenly around the blast")
    void bombletsScatter() {
        final Location center = new Location(alice.getWorld(), 0, 64, 0);
        final List<Location> spots = ClusterBombInteraction.scatter(center, 2, 4);

        assertEquals(4, spots.size());
        for (Location spot : spots) {
            assertEquals(2.0, spot.distance(center), 1e-9);
        }
    }

    @Test
    @DisplayName("a bomblet is thrown on an arc from the blast to where it lands")
    void bombletArc() {
        final Location from = new Location(alice.getWorld(), 0, 64, 0);
        final Location to = new Location(alice.getWorld(), 4, 62, 0);

        assertEquals(0.0, ClusterBombInteraction.arc(from, to, 0, 1.5).distance(from), 1e-9);
        assertEquals(0.0, ClusterBombInteraction.arc(from, to, 1, 1.5).distance(to), 1e-9);
        final Location top = ClusterBombInteraction.arc(from, to, 0.5, 1.5);
        assertEquals(2.0, top.getX(), 1e-9);
        assertEquals(63 + 1.5, top.getY(), 1e-9);
    }

    @Test
    @DisplayName("a bomblet lands on the ground, not inside a block or in the air")
    void bombletLandsOnGround() {
        final World world = alice.getWorld();
        for (int y = 55; y <= 70; y++) {
            world.getBlockAt(5, y, 5).setType(Material.AIR);
        }
        world.getBlockAt(5, 60, 5).setType(Material.STONE);

        // In the air above the ground: drops onto it
        assertEquals(61.1, ClusterBombInteraction.landing(new Location(world, 5.5, 63.2, 5.5)).getY(), 1e-9);
        // Inside the ground: climbs onto it
        assertEquals(61.1, ClusterBombInteraction.landing(new Location(world, 5.5, 60.4, 5.5)).getY(), 1e-9);
        // Nothing to land on in reach: goes off where it is
        assertEquals(69.0, ClusterBombInteraction.landing(new Location(world, 5.5, 69.0, 5.5)).getY(), 1e-9);
    }

    @Test
    @DisplayName("the field grows a ring a second until it has grown its most or burns out")
    void fieldGrows() {
        assertEquals(List.of(4.0, 5.0), WildfireInteraction.rings(3, 1, 2, 10));
        assertEquals(List.of(4.0, 5.0), WildfireInteraction.rings(3, 1, 4, 3));
        assertEquals(List.of(), WildfireInteraction.rings(3, 0, 4, 10));
    }

    @Test
    @DisplayName("the field waits to grow until most of the burst has come down")
    void growsOnceSettled() {
        assertTrue(WildfireInteraction.settled(List.of()));
        assertFalse(WildfireInteraction.settled(List.of(flame(false, true), flame(false, true), flame(true, true))));
        assertTrue(WildfireInteraction.settled(List.of(flame(true, true), flame(false, true), flame(true, true))));
        assertTrue(WildfireInteraction.settled(List.of(flame(false, false), flame(true, true))));
    }

    private Item flame(boolean onGround, boolean valid) {
        final Item item = mock(Item.class);
        when(item.isOnGround()).thenReturn(onGround);
        when(item.isValid()).thenReturn(valid);
        when(item.isDead()).thenReturn(!valid);
        return item;
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, items);
    }
}
