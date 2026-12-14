package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteOverrides;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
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
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Brute's second wave of overrides (CLANS-300): Headhunter, Aftershock, Rampage and Bellow, each only for the player
 * with the crystal, and each driving the cooldown hooks or stats it promises.
 */
@DisplayName("Brute second-wave overrides")
class BruteSecondWaveOverridesTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final SkillCooldowns cooldowns = mock(SkillCooldowns.class);
    private final AugmentItemTypes items = mock(AugmentItemTypes.class);
    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<UUID, List<SkillAugmentTier>> held = new HashMap<>();

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock alice;
    private PlayerMock bob;
    private ActorStateStore state;
    private Skullsplitter skullsplitter;
    private SkullsplitterInteraction skullsplitterBase;
    private SeismicSlam seismicSlam;
    private SeismicSlamInteraction seismicSlamBase;
    private Takedown takedown;
    private TakedownInteraction takedownBase;
    private ThreateningShout shout;
    private ThreateningShoutInteraction shoutBase;
    private AugmentSkillOverrides overrides;
    private SkillStatService stats;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // Takedown slows both sides, and the effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        state = InteractionRuns.state();

        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final ChampionsManager manager = mock(ChampionsManager.class, Answers.RETURNS_DEEP_STUBS);
        when(manager.getSkillStats()).thenReturn(SkillStatService.unmodified());
        skullsplitter = new Skullsplitter(champions, manager, mock(SkillProjectiles.class));
        skullsplitter.loadConfig();
        seismicSlam = new SeismicSlam(champions, manager);
        seismicSlam.loadConfig();
        takedown = new Takedown(champions, manager);
        takedown.loadConfig();
        shout = new ThreateningShout(champions, manager);
        shout.loadConfig();

        skullsplitterBase = new SkullsplitterInteraction(skullsplitter, levels, costs, effects, damage,
                mock(SkillProjectiles.class));
        seismicSlamBase = new SeismicSlamInteraction(seismicSlam, levels, costs, effects, state, damage);
        takedownBase = new TakedownInteraction(takedown, levels, costs, mock(TaskScheduler.class), effects, state,
                damage);
        shoutBase = new ThreateningShoutInteraction(shout, levels, costs, champions, effects, damage);

        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(held.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.of(skullsplitterBase, seismicSlamBase, takedownBase, shoutBase)),
                List.of(BruteOverrides.headhunter(skullsplitterBase,
                                (own, enemies) -> new HeadhunterInteraction(own, cooldowns, enemies)),
                        BruteOverrides.aftershock(seismicSlamBase, (skill, perHit, fall) ->
                                new AftershockInteraction(skill, levels, costs, effects, state, damage, cooldowns,
                                        perHit, fall)),
                        BruteOverrides.rampage(takedownBase, (skill, velocity, onHit) -> new RampageInteraction(skill,
                                levels, costs, mock(TaskScheduler.class), effects, state, damage, cooldowns,
                                velocity, onHit)),
                        BruteOverrides.bellow(shoutBase)));
        stats = new SkillStatService(Set.of(TestOverrideStats.of(overrides)), SkillStatFloors::defaults);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    // MARK: Headhunter

    @Test
    @DisplayName("Headhunter is a Mythical that rewrites Alice's Skullsplitter only; Bob keeps Skullsplitter")
    void headhunterOnlyForAlice() {
        assertEquals(ItemRarity.MYTHICAL, catalogue.get("headhunter").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("headhunter")));

        final HeadhunterInteraction headhunter = assertInstanceOf(HeadhunterInteraction.class,
                overrides.override(alice, skullsplitter, SkillType.AXE, skullsplitterBase));
        assertSame(skullsplitter, headhunter.getSkill());
        assertEquals(2, headhunter.getEnemies());
        assertNull(overrides.override(bob, skullsplitter, SkillType.AXE, skullsplitterBase));
    }

    @Test
    @DisplayName("a cleaving throw passes through the first enemy, and resets the cooldown once it has hit 2")
    void headhunterResetsOnTheSecondHit() {
        held.put(alice.getUniqueId(), List.of(tier("headhunter")));
        final HeadhunterInteraction headhunter = (HeadhunterInteraction) overrides.override(alice, skullsplitter, SkillType.AXE,
                skullsplitterBase);

        final ProjectileModifiers modifiers = headhunter.headhunt(alice, ProjectileModifiers.SINGLE);
        assertEquals(1, modifiers.pierces());
        final Set<UUID> hits = modifiers.hitSet();
        assertSame(hits, modifiers.hitSet(), "the axes of one throw count their hits together");

        hits.add(UUID.randomUUID());
        verify(cooldowns, never()).reset(alice, skullsplitter);
        hits.add(UUID.randomUUID());
        hits.add(UUID.randomUUID());
        verify(cooldowns, times(1)).reset(alice, skullsplitter);
    }

    @Test
    @DisplayName("Headhunter keeps more pierces than its own when the throw already had them")
    void headhunterKeepsPierces() {
        held.put(alice.getUniqueId(), List.of(tier("headhunter")));
        final HeadhunterInteraction headhunter = (HeadhunterInteraction) overrides.override(alice, skullsplitter, SkillType.AXE,
                skullsplitterBase);
        assertEquals(3, headhunter.headhunt(alice, ProjectileModifiers.SINGLE.withPierces(3)).pierces());
    }

    // MARK: Aftershock

    @Test
    @DisplayName("Aftershock is a Mythical that rewrites Alice's Seismic Slam only; Bob keeps Seismic Slam")
    void aftershockOnlyForAlice() {
        assertEquals(ItemRarity.MYTHICAL, catalogue.get("aftershock").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("aftershock")));

        final AftershockInteraction aftershock = assertInstanceOf(AftershockInteraction.class,
                overrides.override(alice, seismicSlam, SkillType.AXE, seismicSlamBase));
        assertSame(seismicSlam, aftershock.getSkill());
        assertEquals(0.25, aftershock.getCooldownPerHit(), 1e-9);
        assertEquals(2, aftershock.getFallDamageMultiplier(), 1e-9);
        assertEquals(1, aftershock.getBackground().size(), "its own landing tick");
        assertNull(overrides.override(bob, seismicSlam, SkillType.AXE, seismicSlamBase));
    }

    @Test
    @DisplayName("each enemy the landing hits takes 25% of the cooldown off, up to all of it; no hit, no change")
    void aftershockCutsTheCooldownPerHit() {
        held.put(alice.getUniqueId(), List.of(tier("aftershock")));
        final AftershockInteraction aftershock = (AftershockInteraction) overrides.override(alice, seismicSlam,
                SkillType.AXE, seismicSlamBase);

        aftershock.slammed(alice, 1, 0);
        verify(cooldowns, never()).reduceByFraction(any(org.bukkit.entity.Player.class),
                any(me.mykindos.betterpvp.champions.champions.skills.Skill.class), anyDouble());
        aftershock.slammed(alice, 1, 2);
        verify(cooldowns).reduceByFraction(alice, seismicSlam, 0.5);
        aftershock.slammed(alice, 1, 6);
        verify(cooldowns).reduceByFraction(alice, seismicSlam, 1.0);
        seismicSlamBase.slammed(bob, 1, 3);
        verify(cooldowns, never()).reduceByFraction(org.mockito.ArgumentMatchers.eq(bob),
                any(me.mykindos.betterpvp.champions.champions.skills.Skill.class), anyDouble());
    }

    @Test
    @DisplayName("the bonus damage for each 10 blocks fallen, and its cap, are doubled")
    void aftershockDoublesTheFallBonus() {
        held.put(alice.getUniqueId(), List.of(tier("aftershock")));
        final AftershockInteraction aftershock = (AftershockInteraction) overrides.override(alice, seismicSlam,
                SkillType.AXE, seismicSlamBase);
        final World world = alice.getWorld();
        alice.teleport(new Location(world, 0.5, 100, 0.5));
        bob.teleport(new Location(world, 1.5, 100, 0.5));
        final int maxY = 130;

        final double radius = seismicSlam.getRadius(1);
        final double factor = 1 - 1 / radius;
        final double perTen = seismicSlam.getBonusDamagePerTenBlocks(1);
        final double expected = (Math.min(16, 3 * perTen * 2) - Math.min(8, 3 * perTen)) * factor;
        assertTrue(perTen > 0, "Seismic Slam has a fall bonus to double");
        assertEquals(expected, aftershock.calculateDamage(alice, 1, bob, maxY)
                - seismicSlamBase.calculateDamage(alice, 1, bob, maxY), 1e-9);
    }

    // MARK: Rampage

    @Test
    @DisplayName("Rampage is a Legendary that rewrites Alice's Takedown with +35% velocity; Bob keeps Takedown")
    void rampageOnlyForAlice() {
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("rampage").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("rampage")));

        final RampageInteraction rampage = assertInstanceOf(RampageInteraction.class,
                overrides.override(alice, takedown, SkillType.AXE, takedownBase));
        assertSame(takedown, rampage.getSkill());
        assertEquals(takedownBase.velocityStrength() * 1.35, rampage.velocityStrength(), 1e-9);
        assertEquals(0.5, rampage.getCooldownOnHit(), 1e-9);
        assertNull(overrides.override(bob, takedown, SkillType.AXE, takedownBase));
    }

    @Test
    @DisplayName("the lunge takes down every enemy it meets, each once, and halves the cooldown on its first hit only")
    void rampageHitsSeveral() {
        held.put(alice.getUniqueId(), List.of(tier("rampage")));
        final RampageInteraction rampage = (RampageInteraction) overrides.override(alice, takedown, SkillType.AXE,
                takedownBase);
        final PlayerMock first = server.addPlayer("First");
        final PlayerMock second = server.addPlayer("Second");

        assertFalse(rampage.collide(alice, 1, first), "the lunge goes on");
        assertFalse(rampage.canHit(alice, first), "each enemy once");
        assertTrue(rampage.canHit(alice, second));
        assertFalse(rampage.collide(alice, 1, second));

        verify(cooldowns, times(1)).reduceByFraction(alice, takedown, 0.5);
        // Two takedowns, each a hit and a recoil
        verify(damage, times(4)).processDamageEvent(any());
        assertTrue(takedownBase.collide(bob, 1, first), "plain Takedown ends on its first hit");
        assertNotNull(state);
    }

    // MARK: Bellow

    @Test
    @DisplayName("Bellow keeps Alice's Threatening Shout and widens its hit radius by 50%; Bob's is unchanged")
    void bellowWidensTheRadius() {
        assertEquals(ItemRarity.LEGENDARY, catalogue.get("bellow").rarity(1));
        held.put(alice.getUniqueId(), List.of(tier("bellow")));

        assertSame(shoutBase, overrides.override(alice, shout, SkillType.AXE, shoutBase));
        assertEquals(3.0, stats.apply(alice, shout, SkillStat.RADIUS, 2.0), 1e-9);
        assertEquals(2.0, stats.apply(bob, shout, SkillStat.RADIUS, 2.0), 1e-9);
        assertNull(overrides.override(bob, shout, SkillType.AXE, shoutBase));
    }

    private SkillAugmentTier tier(String id) {
        return new SkillAugmentTier(catalogue.get(id), 1, items);
    }
}
