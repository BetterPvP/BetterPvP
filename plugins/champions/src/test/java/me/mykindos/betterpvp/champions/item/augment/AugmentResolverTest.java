package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrow;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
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
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The augments that apply to a player's skill (CLANS-215): the held weapon's for an active skill, all worn armour's
 * for a passive, kept only when the augment affects the skill, and worked out again when the weapon, armour or build
 * changes.
 */
@DisplayName("Resolving a player's active augments")
class AugmentResolverTest {

    private static final Map<Material, SkillType> WEAPONS = Map.of(
            Material.IRON_SWORD, SkillType.SWORD, Material.DIAMOND_SWORD, SkillType.SWORD,
            Material.IRON_AXE, SkillType.AXE, Material.BOW, SkillType.BOW);

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<Material, List<Socketable>> sockets = new EnumMap<>(Material.class);
    private final Set<Skill> build = new HashSet<>();
    private final AtomicInteger tick = new AtomicInteger();
    private final AtomicInteger reads = new AtomicInteger();

    private final Skill staticLazer = skill("Static Lazer", Role.MAGE, SkillType.SWORD);
    private final Skill fireBlast = skill(FireBlast.class, "Fire Blast", Role.MAGE, SkillType.AXE,
            SkillTag.PROJECTILE, SkillTag.AREA);
    private final Skill napalm = skill(NapalmArrow.class, "Napalm Arrow", Role.RANGER, SkillType.BOW,
            SkillTag.PROJECTILE);
    private final Skill sharpshooter = skill("Sharpshooter", Role.RANGER, SkillType.BOW);
    private final Skill backstab = skill(Backstab.class, "Backstab", Role.ASSASSIN, SkillType.PASSIVE_B);
    private final Skill smokeBomb = skill(SmokeBomb.class, "Smoke Bomb", Role.ASSASSIN, SkillType.PASSIVE_A);
    private final Skill global = skill("Swim", null, SkillType.GLOBAL);

    private ServerMock server;
    private PlayerMock player;
    private AugmentResolver resolver;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        resolver = new AugmentResolver(item -> WEAPONS.get(item.getType()),
                item -> {
                    reads.incrementAndGet();
                    return sockets.getOrDefault(item.getType(), List.of());
                },
                (who, skill) -> who == player && build.contains(skill),
                tick::get);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an active skill reads the held weapon of its type only, and swapping weapons swaps the augments")
    void weaponSwap() {
        build.addAll(List.of(staticLazer, fireBlast));
        final SkillAugmentTier swiftness2 = tier("swiftness", 2);
        final SkillAugmentTier swordMastery1 = tier("sword-mastery", 1);
        final SkillAugmentTier axeMastery2 = tier("axe-mastery", 2);
        sockets.put(Material.IRON_SWORD, List.of(swiftness2, swordMastery1, swiftness2));
        sockets.put(Material.IRON_AXE, List.of(axeMastery2));
        sockets.put(Material.DIAMOND_SWORD, List.of(tier("potency", 3)));

        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        final AugmentContext sword = resolver.getAugments(player, staticLazer);
        assertEquals(List.of(new AugmentContext.ActiveAugment(swiftness2, 2),
                new AugmentContext.ActiveAugment(swordMastery1, 1)), sword.augments());
        assertTrue(resolver.getAugments(player, fireBlast).isEmpty(), "the axe skill reads no sword");

        swapTo(new ItemStack(Material.IRON_AXE));
        assertTrue(resolver.getAugments(player, staticLazer).isEmpty(), "the sword's crystals left with it");
        assertEquals(List.of(new AugmentContext.ActiveAugment(axeMastery2, 1)),
                resolver.getAugments(player, fireBlast).augments());

        swapTo(new ItemStack(Material.DIAMOND_SWORD));
        assertTrue(resolver.getAugments(player, staticLazer).has(GenericAugments.POTENCY));
        assertEquals(1, resolver.getAugments(player, staticLazer).augments().size());

        swapTo(new ItemStack(Material.STICK));
        assertTrue(resolver.getAugments(player, staticLazer).isEmpty(), "a stick is no skill weapon");
    }

    @Test
    @DisplayName("a passive adds up every worn armour piece, ignores the held weapon, and follows armour changes")
    void armourChange() {
        build.addAll(List.of(backstab, smokeBomb));
        final SkillAugmentTier swiftness1 = tier("swiftness", 1);
        final SkillAugmentTier passiveMastery = tier("passive-mastery", 1);
        final SkillAugmentTier ambush = tier("ambush", 1);
        sockets.put(Material.LEATHER_HELMET, List.of(swiftness1));
        sockets.put(Material.LEATHER_BOOTS, List.of(swiftness1, passiveMastery, ambush));
        sockets.put(Material.IRON_SWORD, List.of(tier("efficiency", 1)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        player.getInventory().setItem(EquipmentSlot.HEAD, new ItemStack(Material.LEATHER_HELMET));
        player.getInventory().setItem(EquipmentSlot.FEET, new ItemStack(Material.LEATHER_BOOTS));

        final AugmentContext backstabAugments = resolver.getAugments(player, backstab);
        assertEquals(List.of(new AugmentContext.ActiveAugment(swiftness1, 2),
                new AugmentContext.ActiveAugment(passiveMastery, 1),
                new AugmentContext.ActiveAugment(ambush, 1)), backstabAugments.augments());
        assertEquals(1, backstabAugments.bonusLevels());
        assertEquals(0.92 * 0.92, backstabAugments.reductionMultiplier(AugmentValueKeys.COOLDOWN_REDUCTION), 1e-9);
        assertEquals(List.of(new AugmentContext.ActiveAugment(ambush, 1)), backstabAugments.overrides());
        assertTrue(!resolver.getAugments(player, smokeBomb).has(AssassinAugments.AMBUSH), "Ambush only rewrites Backstab");

        player.getInventory().setItem(EquipmentSlot.FEET, null);
        changed();
        assertEquals(List.of(new AugmentContext.ActiveAugment(swiftness1, 1)),
                resolver.getAugments(player, backstab).augments());

        player.getInventory().setItem(EquipmentSlot.HEAD, null);
        changed();
        assertTrue(resolver.getAugments(player, backstab).isEmpty());
    }

    @Test
    @DisplayName("a build change moves a weapon's augments to the new skill, and only if they affect it")
    void buildChange() {
        build.add(napalm);
        final SkillAugmentTier multishot1 = tier("multishot", 1);
        final SkillAugmentTier wildfire = tier("wildfire", 1);
        final SkillAugmentTier bowMastery2 = tier("bow-mastery", 2);
        sockets.put(Material.BOW, List.of(multishot1, wildfire, bowMastery2));
        player.getInventory().setItemInMainHand(new ItemStack(Material.BOW));

        assertEquals(List.of(new AugmentContext.ActiveAugment(multishot1, 1),
                new AugmentContext.ActiveAugment(wildfire, 1),
                new AugmentContext.ActiveAugment(bowMastery2, 1)), resolver.getAugments(player, napalm).augments());
        assertEquals(2, resolver.getAugments(player, napalm).bonusLevels());

        build.remove(napalm);
        build.add(sharpshooter);
        changed();

        assertTrue(resolver.getAugments(player, napalm).isEmpty(), "a skill out of the build takes no augments");
        assertEquals(List.of(new AugmentContext.ActiveAugment(bowMastery2, 1)),
                resolver.getAugments(player, sharpshooter).augments(),
                "Multishot needs a projectile skill and Wildfire rewrites Napalm Arrow only");
    }

    @Test
    @DisplayName("results are cached until the player is invalidated")
    void cached() {
        build.add(staticLazer);
        sockets.put(Material.IRON_SWORD, List.of(tier("swiftness", 1)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));

        final AugmentContext first = resolver.getAugments(player, staticLazer);
        final int readsAfterFirst = reads.get();
        assertSame(first, resolver.getAugments(player, staticLazer));
        assertEquals(readsAfterFirst, reads.get(), "a cached lookup reads no item");

        sockets.put(Material.IRON_SWORD, List.of());
        assertSame(first, resolver.getAugments(player, staticLazer), "nothing said the item changed");

        changed();
        assertTrue(resolver.getAugments(player, staticLazer).isEmpty());
    }

    @Test
    @DisplayName("in the tick a player is invalidated, results are worked out but not kept")
    void notKeptInTheInvalidatedTick() {
        build.add(staticLazer);
        sockets.put(Material.IRON_SWORD, List.of(tier("swiftness", 1)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));

        // A role change is announced before the new role is stored: the lookup here still sees the old state
        resolver.invalidate(player.getUniqueId());
        assertTrue(resolver.getAugments(player, staticLazer).has(GenericAugments.SWIFTNESS));
        build.remove(staticLazer);
        assertTrue(resolver.getAugments(player, staticLazer).isEmpty(), "the stale result was not kept");

        tick.incrementAndGet();
        build.add(staticLazer);
        final AugmentContext settled = resolver.getAugments(player, staticLazer);
        assertSame(settled, resolver.getAugments(player, staticLazer), "kept again from the next tick");
    }

    @Test
    @DisplayName("global skills take no augments")
    void globalSkills() {
        build.add(global);
        sockets.put(Material.IRON_SWORD, List.of(tier("swiftness", 1)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));

        assertSame(AugmentContext.EMPTY, resolver.getAugments(player, global));
    }

    @Test
    @DisplayName("increases add up before multiplying, reductions multiply copy by copy")
    void stacking() {
        final AugmentContext context = AugmentContext.of(List.of(tier("potency", 1), tier("potency", 2),
                tier("efficiency", 4), tier("efficiency", 4)));

        assertEquals(1 + 0.06 + 0.10, context.increaseMultiplier(AugmentValueKeys.DAMAGE_INCREASE), 1e-9);
        assertEquals(0.75 * 0.75, context.reductionMultiplier(AugmentValueKeys.ENERGY_REDUCTION), 1e-9);
        assertEquals(1, context.reductionMultiplier(AugmentValueKeys.COOLDOWN_REDUCTION), 1e-9);
        assertEquals(2, context.copies(catalogue.get("potency")));
        assertEquals(0, context.bonusLevels());
    }

    /** Moves to the next tick and invalidates the player, as {@code SkillChainProvider} does on a change. */
    private void changed() {
        tick.incrementAndGet();
        resolver.invalidate(player.getUniqueId());
        tick.incrementAndGet();
    }

    private void swapTo(ItemStack item) {
        player.getInventory().setItemInMainHand(item);
        changed();
    }

    private final Map<String, SkillAugmentTier> tiers = new HashMap<>();

    /** One socketable per augment and tier, as the registry keeps them. */
    private SkillAugmentTier tier(String id, int tier) {
        return tiers.computeIfAbsent(id + "_" + tier,
                key -> new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class)));
    }

    private static Skill skill(String name, Role role, SkillType type, SkillTag... tags) {
        return skill(Skill.class, name, role, type, tags);
    }

    /** A skill of {@code skillClass}, which a skill-specific augment for that class targets. */
    private static Skill skill(Class<? extends Skill> skillClass, String name, Role role, SkillType type,
                               SkillTag... tags) {
        final Skill skill = mock(skillClass);
        when(skill.getName()).thenReturn(name);
        when(skill.getClassType()).thenReturn(role);
        when(skill.getType()).thenReturn(type);
        final Set<SkillTag> tagSet = new HashSet<>(List.of(tags));
        when(skill.getSkillTags()).thenReturn(tagSet);
        for (SkillTag tag : SkillTag.values()) {
            when(skill.hasSkillTag(tag)).thenReturn(tagSet.contains(tag));
        }
        return skill;
    }
}
