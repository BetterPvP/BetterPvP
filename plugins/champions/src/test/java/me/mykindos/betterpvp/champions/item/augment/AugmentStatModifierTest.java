package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatFloors;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Stat augments change the numbers of a player's skills (CLANS-217): reductions multiply copy by copy, increases add
 * up before they multiply, Expanse only reaches area skills, overrides' own values are left alone and floors hold.
 */
@DisplayName("Stat augments")
class AugmentStatModifierTest {

    private static final double DELTA = 1e-9;
    private static final Map<Material, SkillType> WEAPONS = Map.of(
            Material.IRON_SWORD, SkillType.SWORD, Material.IRON_AXE, SkillType.AXE);

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<Material, List<Socketable>> sockets = new EnumMap<>(Material.class);
    private final Set<Skill> build = new HashSet<>();
    private final AtomicInteger tick = new AtomicInteger();

    private ServerMock server;
    private PlayerMock player;
    private PlayerMock other;
    private AugmentResolver resolver;
    private AugmentStatModifier modifier;
    private SkillStatService stats;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        other = server.addPlayer();
        SkillAugments.launch().forEach(augment -> catalogue.put(augment.getId(), augment));
        resolver = new AugmentResolver(item -> WEAPONS.get(item.getType()),
                item -> sockets.getOrDefault(item.getType(), List.of()),
                (who, skill) -> build.contains(skill),
                tick::get);
        modifier = new AugmentStatModifier(() -> resolver);
        stats = new SkillStatService(Set.of(modifier), SkillStatFloors::defaults);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Swiftness and Efficiency reduce cooldown and energy, each copy multiplying separately")
    void reductions() {
        final Skill fireBlast = equip(skill("Fire Blast", SkillType.AXE, SkillTag.AREA));
        hold(Material.IRON_AXE, tier("swiftness", 3), tier("swiftness", 3), tier("efficiency", 4));

        assertEquals(10 * 0.84 * 0.84, stats.apply(player, fireBlast, SkillStat.COOLDOWN, 10), DELTA);
        assertEquals(40 * 0.75, stats.apply(player, fireBlast, SkillStat.ENERGY, 40), DELTA);
        assertEquals(12, stats.apply(player, fireBlast, SkillStat.DAMAGE, 12), DELTA);
    }

    @Test
    @DisplayName("four Swiftness IV give ×0.41, not ×0.2")
    void diminishingReductions() {
        final Skill slash = equip(skill("Slash", SkillType.SWORD));
        final SkillAugmentTier swiftness4 = tier("swiftness", 4);
        hold(Material.IRON_SWORD, swiftness4, swiftness4, swiftness4, swiftness4);

        assertEquals(Math.pow(0.8, 4), stats.apply(player, slash, SkillStat.COOLDOWN, 1), DELTA);
    }

    @Test
    @DisplayName("Potency and Persistence add up their copies before multiplying once")
    void increases() {
        final Skill slash = equip(skill("Slash", SkillType.SWORD));
        hold(Material.IRON_SWORD, tier("potency", 1), tier("potency", 3), tier("persistence", 2));

        assertEquals(10 * (1 + 0.06 + 0.15), stats.apply(player, slash, SkillStat.DAMAGE, 10), DELTA);
        assertEquals(4 * 1.2, stats.apply(player, slash, SkillStat.DURATION, 4), DELTA);
        assertEquals(10, stats.apply(player, slash, SkillStat.COOLDOWN, 10), DELTA);
    }

    @Test
    @DisplayName("Expanse grows the radius of area skills and does nothing on any other")
    void expanseOnlyOnAreaSkills() {
        final Skill fireBlast = equip(skill("Fire Blast", SkillType.AXE, SkillTag.AREA));
        final Skill slash = equip(skill("Slash", SkillType.SWORD));
        hold(Material.IRON_AXE, tier("expanse", 3));
        sockets.put(Material.IRON_SWORD, List.of(tier("expanse", 3)));

        assertEquals(5 * 1.2, stats.apply(player, fireBlast, SkillStat.RADIUS, 5), DELTA);

        swapTo(Material.IRON_SWORD);
        assertEquals(5, stats.apply(player, slash, SkillStat.RADIUS, 5), DELTA);
    }

    @Test
    @DisplayName("an armour crystal changes the passives, from every worn piece")
    void armourStacksOnPassives() {
        final Skill backstab = equip(skill("Backstab", SkillType.PASSIVE_B));
        sockets.put(Material.LEATHER_HELMET, List.of(tier("potency", 2)));
        sockets.put(Material.LEATHER_BOOTS, List.of(tier("potency", 2)));
        player.getInventory().setItem(EquipmentSlot.HEAD, new ItemStack(Material.LEATHER_HELMET));
        player.getInventory().setItem(EquipmentSlot.FEET, new ItemStack(Material.LEATHER_BOOTS));
        changed();

        assertEquals(2 * 1.2, stats.apply(player, backstab, SkillStat.DAMAGE, 2), DELTA);
    }

    @Test
    @DisplayName("only the player with the crystals is affected")
    void onlyTheHolder() {
        final Skill slash = equip(skill("Slash", SkillType.SWORD));
        hold(Material.IRON_SWORD, tier("swiftness", 1));
        other.getInventory().setItemInMainHand(new ItemStack(Material.STICK));

        assertEquals(9.2, stats.apply(player, slash, SkillStat.COOLDOWN, 10), DELTA);
        assertEquals(10, stats.apply(other, slash, SkillStat.COOLDOWN, 10), DELTA);
    }

    @Test
    @DisplayName("a behaviour override's own values, such as Meteor's damage increase, are not stat augments")
    void overridesAreIgnored() {
        final AugmentContext meteor = AugmentContext.of(List.of(tier("meteor", 1)));

        assertSame(SkillStatModification.NONE, AugmentStatModifier.modification(meteor, SkillStat.DAMAGE));
    }

    @Test
    @DisplayName("a trade-off augment raises one stat and lowers another, from its values alone")
    void tradeOff() {
        final SkillAugment lingering = SkillAugment.builder(AugmentId.of("lingering"), "Lingering", AugmentKind.STAT,
                        ItemRarity.UNCOMMON, 2)
                .value(AugmentValueKey.percent("duration-increase"), 0.25, 0.4)
                .value(AugmentValueKey.percent("damage-reduction"), 0.1, 0.15)
                .build();
        final SkillAugmentTier lingering2 = new SkillAugmentTier(lingering, 2, mock(AugmentItemTypes.class));
        final AugmentContext context = AugmentContext.of(List.of(lingering2, lingering2));

        assertEquals(new SkillStatModification(0, 0.8, 1),
                AugmentStatModifier.modification(context, SkillStat.DURATION));
        assertEquals(0.85 * 0.85, AugmentStatModifier.modification(context, SkillStat.DAMAGE).multiplier(), DELTA);
    }

    @Test
    @DisplayName("a reduction never takes a cooldown below its floor, nor energy below 0")
    void floors() {
        final SkillAugment overcharged = SkillAugment.builder(AugmentId.of("overcharged"), "Overcharged",
                AugmentKind.STAT, ItemRarity.COMMON, 1)
                .value(AugmentValueKey.percent("cooldown-reduction"), 1.5)
                .value(AugmentValueKey.percent("energy-reduction"), 2)
                .build();
        final Skill slash = equip(skill("Slash", SkillType.SWORD));
        hold(Material.IRON_SWORD, new SkillAugmentTier(overcharged, 1, mock(AugmentItemTypes.class)));

        assertEquals(0.1, stats.apply(player, slash, SkillStat.COOLDOWN, 10), DELTA);
        assertEquals(0, stats.apply(player, slash, SkillStat.ENERGY, 40), DELTA);
    }

    @Test
    @DisplayName("at every level to 100, any mix of four reduction crystals keeps cooldown, energy, duration and radius above 0")
    void floorsHoldAtHighLevelsWithStackedReductions() {
        final ChampionsManager manager = mock(ChampionsManager.class);
        when(manager.getSkillStats()).thenReturn(stats);
        final SteepSkill skill = equip(new SteepSkill(manager));
        // The strongest reductions at launch, plus a test crystal for the stats no launch augment reduces
        final SkillAugment shrinking = SkillAugment.builder(AugmentId.of("shrinking"), "Shrinking", AugmentKind.STAT,
                        ItemRarity.COMMON, 1)
                .value(AugmentValueKey.percent("duration-reduction"), 0.5)
                .value(AugmentValueKey.percent("radius-reduction"), 0.5)
                .build();
        final List<Socketable> reductions = List.of(tier("swiftness", 4), tier("efficiency", 4),
                new SkillAugmentTier(shrinking, 1, mock(AugmentItemTypes.class)));

        for (List<Socketable> held : fourOf(reductions)) {
            hold(Material.IRON_AXE, held.toArray(Socketable[]::new));
            for (int level = 1; level <= 100; level++) {
                final String what = held + " at level " + level;
                assertTrue(stats.getCooldown(player, skill, level) >= 0.1, what);
                assertTrue(stats.getEnergy(player, skill, level) > 0, what);
                assertTrue(stats.apply(player, skill, SkillStat.DURATION, skill.duration(level)) > 0, what);
                assertTrue(stats.apply(player, skill, SkillStat.RADIUS, skill.radius(level)) > 0, what);
            }
        }
    }

    @Test
    @DisplayName("a reduction past 100% holds cooldown and radius at their floors, and energy and duration at 0, never below")
    void overReductionStopsAtTheFloor() {
        final ChampionsManager manager = mock(ChampionsManager.class);
        when(manager.getSkillStats()).thenReturn(stats);
        final SteepSkill skill = equip(new SteepSkill(manager));
        final SkillAugment everything = SkillAugment.builder(AugmentId.of("everything"), "Everything", AugmentKind.STAT,
                        ItemRarity.COMMON, 1)
                .value(AugmentValueKey.percent("cooldown-reduction"), 1.5)
                .value(AugmentValueKey.percent("energy-reduction"), 1.5)
                .value(AugmentValueKey.percent("duration-reduction"), 1.5)
                .value(AugmentValueKey.percent("radius-reduction"), 1.5)
                .build();
        final SkillAugmentTier crystal = new SkillAugmentTier(everything, 1, mock(AugmentItemTypes.class));
        hold(Material.IRON_AXE, crystal, crystal, crystal, crystal);

        for (int level : new int[]{1, 5, 9, 10, 11, 50, 1000}) {
            assertEquals(0.1, stats.getCooldown(player, skill, level), DELTA, "level " + level);
            assertEquals(0, stats.getEnergy(player, skill, level), DELTA, "level " + level);
            assertEquals(0, stats.apply(player, skill, SkillStat.DURATION, skill.duration(level)), DELTA);
            assertEquals(Math.min(0.5, skill.radius(level)),
                    stats.apply(player, skill, SkillStat.RADIUS, skill.radius(level)), DELTA,
                    "the radius floor, or the skill's own radius where that is smaller");
        }
    }

    /** Every way to fill four sockets from {@code options}, repeats allowed, order ignored. */
    private static List<List<Socketable>> fourOf(List<Socketable> options) {
        final List<List<Socketable>> fills = new java.util.ArrayList<>();
        for (int a = 0; a < options.size(); a++) {
            for (int b = a; b < options.size(); b++) {
                for (int c = b; c < options.size(); c++) {
                    for (int d = c; d < options.size(); d++) {
                        fills.add(List.of(options.get(a), options.get(b), options.get(c), options.get(d)));
                    }
                }
            }
        }
        return fills;
    }

    @Test
    @DisplayName("the skill's description shows the holder their augmented numbers")
    void description() {
        final ChampionsManager manager = mock(ChampionsManager.class);
        when(manager.getSkillStats()).thenReturn(stats);
        final TestSkill skill = equip(new TestSkill(manager));
        hold(Material.IRON_AXE, tier("swiftness", 4), tier("potency", 3));

        assertEquals("8.0 | 11.5", plain(skill.getDescription(player, 1)));
        assertEquals("10.0 | 10.0", plain(skill.getDescription(other, 1)));
        assertEquals(8, skill.getCooldown(player, 1), DELTA);
    }

    private <T extends Skill> T equip(T skill) {
        build.add(skill);
        return skill;
    }

    private void hold(Material material, Socketable... socketed) {
        sockets.put(material, List.of(socketed));
        swapTo(material);
    }

    private void swapTo(Material material) {
        player.getInventory().setItemInMainHand(new ItemStack(material));
        changed();
    }

    private void changed() {
        tick.incrementAndGet();
        resolver.invalidate(player.getUniqueId());
        tick.incrementAndGet();
    }

    private final Map<String, SkillAugmentTier> tiers = new HashMap<>();

    private SkillAugmentTier tier(String id, int tier) {
        return tiers.computeIfAbsent(id + "_" + tier,
                key -> new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class)));
    }

    private static Skill skill(String name, SkillType type, SkillTag... tags) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getClassType()).thenReturn(Role.MAGE);
        when(skill.getType()).thenReturn(type);
        final Set<SkillTag> tagSet = new HashSet<>(List.of(tags));
        when(skill.getSkillTags()).thenReturn(tagSet);
        for (SkillTag tag : SkillTag.values()) {
            when(skill.hasSkillTag(tag)).thenReturn(tagSet.contains(tag));
        }
        return skill;
    }

    private static String plain(Component[] lines) {
        return PlainTextComponentSerializer.plainText().serialize(lines[0]);
    }

    private static Champions champions() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        return champions;
    }

    /**
     * An axe skill whose own numbers fall with level: a cooldown of 10 less 1 per level and energy of 40 less 5 per
     * level, which pass 0 at high levels before the skill's own level floors, and a duration of 4 less 0.5 per level and
     * a radius of 3 less 0.25 per level, which stop at a quarter of a block or second.
     */
    private static final class SteepSkill extends Skill implements CooldownSkill, EnergySkill {

        SteepSkill(ChampionsManager manager) {
            super(champions(), manager);
        }

        double duration(int level) {
            return Math.max(0.25, 4 - 0.5 * level);
        }

        double radius(int level) {
            return Math.max(0.25, 3 - 0.25 * level);
        }

        @Override
        public String getName() {
            return "Steep Skill";
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[0];
        }

        @Override
        public double getBaseCooldown(int level) {
            return 10 - level;
        }

        @Override
        public float getBaseEnergy(int level) {
            return 40 - 5f * level;
        }

        @Override
        public Role getClassType() {
            return Role.MAGE;
        }

        @Override
        public SkillType getType() {
            return SkillType.AXE;
        }
    }

    /** An axe skill with a cooldown of 10 and a damage of 10, both described as stats. */
    private static final class TestSkill extends Skill implements CooldownSkill, EnergySkill {

        TestSkill(ChampionsManager manager) {
            super(champions(), manager);
        }

        @Override
        public String getName() {
            return "Test Skill";
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[]{Component.text()
                    .append(getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level, 1))
                    .append(Component.text(" | "))
                    .append(getValueComponent(SkillStat.DAMAGE, l -> 10, level, 1))
                    .build()};
        }

        @Override
        public double getBaseCooldown(int level) {
            return 10;
        }

        @Override
        public float getBaseEnergy(int level) {
            return 40;
        }

        @Override
        public Role getClassType() {
            return Role.MAGE;
        }

        @Override
        public SkillType getType() {
            return SkillType.AXE;
        }
    }

}
