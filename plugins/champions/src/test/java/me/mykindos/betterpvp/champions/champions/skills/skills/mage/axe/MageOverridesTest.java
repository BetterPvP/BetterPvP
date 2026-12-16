package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageOverrides;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.OverrideStats;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import org.bukkit.Location;
import org.bukkit.World;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The Mage's behaviour overrides (CLANS-220): Meteor rewrites Fire Blast and Glacial Wall rewrites Ice Prison, only
 * for the player holding the crystal. Everyone else keeps the skill as it was.
 */
@DisplayName("Mage behaviour overrides")
class MageOverridesTest {

    private static final double DELTA = 1e-9;

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private FireBlast fireBlast;
    private IcePrison icePrison;
    private FireBlastInteraction fireBlastBase;
    private IcePrisonInteraction icePrisonBase;
    private SkillOverride meteor;
    private SkillOverride glacialWall;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        fireBlast = new FireBlast(champions, mock(ChampionsManager.class));
        fireBlast.loadConfig();
        icePrison = new IcePrison(champions, mock(ChampionsManager.class));
        icePrison.loadConfig();

        fireBlastBase = new FireBlastInteraction(fireBlast, levels, costs, champions, mock(EffectManager.class),
                mock(DamageEventProcessor.class), mock(SkillProjectiles.class));
        icePrisonBase = new IcePrisonInteraction(icePrison, levels, costs, mock(WorldBlockHandler.class),
                mock(ThrowableHandler.class), mock(CooldownManager.class));

        meteor = MageOverrides.meteor(fireBlastBase,
                (own, range, delay) -> new MeteorInteraction(own, levels, costs, champions, range, delay));
        glacialWall = MageOverrides.glacialWall(icePrisonBase);
        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(fireBlastBase, icePrisonBase)),
                List.of(meteor, glacialWall));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Meteor replaces Alice's Fire Blast, called down 30 blocks away after 1 s; Bob keeps Fire Blast")
    void meteorOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("meteor", 1)));

        final MeteorInteraction interaction = assertInstanceOf(MeteorInteraction.class,
                overrides.override(alice, fireBlast, SkillType.AXE, fireBlastBase));
        assertSame(fireBlast, interaction.getSkill());
        assertEquals(30.0, interaction.getRange(), DELTA);
        assertEquals(1.0, interaction.getDelay(), DELTA);
        assertNull(overrides.override(bob, fireBlast, SkillType.AXE, fireBlastBase));
    }

    @Test
    @DisplayName("Meteor's explosion is 1.5x as wide and deals 25% more damage, and leaves other stats alone")
    void meteorStats() {
        final SkillAugmentTier tier = tier("meteor", 1);
        final OverrideStats meteorStats = tier.getAugment().getOverrideStats();
        final OverrideStats.Use use = new OverrideStats.Use(alice, fireBlast, fireBlastBase, tier);

        assertEquals(1.5, meteorStats.change(use, SkillStat.RADIUS).multiplier(), DELTA);
        assertEquals(1.25, meteorStats.change(use, SkillStat.DAMAGE).multiplier(), DELTA);
        assertEquals(SkillStatModification.NONE, meteorStats.change(use, SkillStat.COOLDOWN));
    }

    @Test
    @DisplayName("Glacial Wall replaces Alice's Ice Prison with a wall 7 wide and 3 high; Bob keeps Ice Prison")
    void glacialWallOnlyForAlice() {
        held.put(alice.getUniqueId(), List.of(tier("glacial-wall", 1)));
        final GlacialWallInteraction wall = assertInstanceOf(GlacialWallInteraction.class,
                overrides.override(alice, icePrison, SkillType.AXE, icePrisonBase));
        assertSame(icePrison, wall.getSkill());
        assertEquals(7, wall.getWidth());
        assertEquals(3, wall.getHeight());
        assertNull(overrides.override(bob, icePrison, SkillType.AXE, icePrisonBase));
    }

    @Test
    @DisplayName("each override only rewrites its own skill")
    void ownSkillOnly() {
        held.put(alice.getUniqueId(), List.of(tier("glacial-wall", 1)));
        assertNull(overrides.override(alice, fireBlast, SkillType.AXE, fireBlastBase));
        held.put(alice.getUniqueId(), List.of(tier("meteor", 1)));
        assertNull(overrides.override(alice, icePrison, SkillType.AXE, icePrisonBase));
    }

    @Test
    @DisplayName("a wall stands across the line from the mage, centred on where the orb landed, a block per position")
    void wallShape() {
        final World world = alice.getWorld();
        final Location from = new Location(world, 0.5, 64, 0.5);
        final Location landed = new Location(world, 0.5, 64, 10.5); // straight ahead along +z

        final List<Location> blocks = GlacialWallInteraction.wall(from, landed, 5, 3);

        assertEquals(15, blocks.size());
        assertTrue(blocks.stream().allMatch(block -> block.getBlockZ() == 10), "across the line of sight");
        assertEquals(List.of(-2, -1, 0, 1, 2), blocks.subList(0, 5).stream().map(Location::getBlockX).toList());
        assertEquals(List.of(64, 65, 66), List.of(blocks.get(0).getBlockY(), blocks.get(5).getBlockY(),
                blocks.get(10).getBlockY()));

        final List<Location> sideways = GlacialWallInteraction.wall(from, new Location(world, 10.5, 64, 0.5), 5, 3);
        assertTrue(sideways.stream().allMatch(block -> block.getBlockX() == 10), "turned with the mage's facing");
    }

    @Test
    @DisplayName("Meteor lands on the block the mage looks at, or the ground at its range")
    void meteorTarget() {
        final World world = alice.getWorld();
        alice.teleport(new Location(world, 0.5, 100, 0.5, 0, 0)); // looking along +z, nothing in sight

        final Location target = MeteorInteraction.target(alice, 30);

        assertEquals(30.0, target.toVector().setY(0).distance(alice.getEyeLocation().toVector().setY(0)), 0.5);
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, items);
    }
}
