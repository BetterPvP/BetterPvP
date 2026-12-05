package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazer;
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
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Which skills a socketed crystal reaches (CLANS-224), over the whole launch catalogue: a weapon's crystals only reach
 * the active skill of that weapon, armour crystals only reach passives, tag filters hold, and a skill-specific override
 * only reaches its own skill.
 */
@DisplayName("Which skills an augment applies to")
class AugmentApplicabilityTest {

    private static final Map<Material, SkillType> WEAPONS = Map.of(
            Material.IRON_SWORD, SkillType.SWORD, Material.IRON_AXE, SkillType.AXE, Material.BOW, SkillType.BOW);

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<Material, List<Socketable>> sockets = new EnumMap<>(Material.class);

    private final Skill staticLazer = skill(StaticLazer.class, "Static Lazer", Role.MAGE, SkillType.SWORD);
    private final Skill fireBlast = skill(FireBlast.class, "Fire Blast", Role.MAGE, SkillType.AXE,
            SkillTag.PROJECTILE, SkillTag.AREA);
    private final Skill blink = skill(Blink.class, "Blink", Role.ASSASSIN, SkillType.AXE, SkillTag.MOVEMENT);
    private final Skill napalm = skill(NapalmArrow.class, "Napalm Arrow", Role.RANGER, SkillType.BOW,
            SkillTag.PROJECTILE);
    private final Skill backstab = skill(Backstab.class, "Backstab", Role.ASSASSIN, SkillType.PASSIVE_B,
            SkillTag.MELEE);
    private final Skill smokeBomb = skill(SmokeBomb.class, "Smoke Bomb", Role.ASSASSIN, SkillType.PASSIVE_A);
    private final List<Skill> actives = List.of(staticLazer, fireBlast, blink, napalm);
    private final List<Skill> passives = List.of(backstab, smokeBomb);
    private final Set<Skill> build = new HashSet<>(List.of(staticLazer, fireBlast, blink, napalm, backstab, smokeBomb));

    private PlayerMock player;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("every crystal in a held weapon reaches only that weapon's active skills it applies to, never a passive")
    void weaponCrystalsNeverReachPassives() {
        for (SkillAugmentTier tier : everyTier()) {
            for (Material weapon : WEAPONS.keySet()) {
                clear();
                sockets.put(weapon, List.of(tier));
                player.getInventory().setItemInMainHand(new ItemStack(weapon));

                for (Skill passive : passives) {
                    assertTrue(augments(passive).isEmpty(), tier + " in a " + weapon + " reached " + passive.getName());
                }
                for (Skill active : actives) {
                    final boolean expected = active.getType() == WEAPONS.get(weapon) && tier.getAugment().appliesTo(active);
                    assertEquals(expected, augments(active).has(tier.getAugment().getAugmentId()),
                            tier + " in a " + weapon + " on " + active.getName());
                }
            }
        }
    }

    @Test
    @DisplayName("every crystal in worn armour reaches only the passives it applies to, never an active skill")
    void armourCrystalsNeverReachActives() {
        for (SkillAugmentTier tier : everyTier()) {
            clear();
            sockets.put(Material.LEATHER_CHESTPLATE, List.of(tier));
            player.getInventory().setItem(EquipmentSlot.CHEST, new ItemStack(Material.LEATHER_CHESTPLATE));
            // An armour crystal reaches no active skill, even while the weapon is held
            player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));

            for (Skill active : actives) {
                assertTrue(augments(active).isEmpty(), tier + " in armour reached " + active.getName());
            }
            for (Skill passive : passives) {
                assertEquals(tier.getAugment().appliesTo(passive),
                        augments(passive).has(tier.getAugment().getAugmentId()),
                        tier + " in armour on " + passive.getName());
            }
        }
    }

    @Test
    @DisplayName("weapon-only and passive-only augments never apply across, and ANY ones apply to both")
    void targetsSplitWeaponsFromPassives() {
        for (String id : List.of("sword-mastery", "axe-mastery", "bow-mastery", "multishot", "pierce", "chain",
                "echo", "concentrated")) {
            for (Skill passive : passives) {
                assertFalse(catalogue.get(id).appliesTo(passive), id + " applies to " + passive.getName());
            }
        }
        for (Skill active : actives) {
            assertFalse(catalogue.get("passive-mastery").appliesTo(active), "Passive Mastery on " + active.getName());
        }
        for (String id : List.of("swiftness", "efficiency", "potency", "persistence")) {
            assertTrue(catalogue.get(id).appliesTo(fireBlast), id);
            assertTrue(catalogue.get(id).appliesTo(backstab), id);
        }
    }

    @Test
    @DisplayName("tag filters: Expanse and Concentrated need an area skill, Multishot, Pierce and Chain a projectile one")
    void tagFilters() {
        for (String id : List.of("expanse", "concentrated")) {
            sockets.put(Material.IRON_AXE, List.of(tier(id, 1)));
            player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));
            assertTrue(augments(fireBlast).has(AugmentId.of(id)), id + " on the area skill");
            assertFalse(augments(blink).has(AugmentId.of(id)), id + " on a skill without the area tag");
        }
        for (String id : List.of("multishot", "pierce", "chain")) {
            sockets.put(Material.IRON_AXE, List.of(tier(id, 1)));
            sockets.put(Material.BOW, List.of(tier(id, 1)));
            player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));
            assertTrue(augments(fireBlast).has(AugmentId.of(id)), id + " on a projectile axe skill");
            assertFalse(augments(blink).has(AugmentId.of(id)), id + " on a skill without the projectile tag");
            player.getInventory().setItemInMainHand(new ItemStack(Material.BOW));
            assertTrue(augments(napalm).has(AugmentId.of(id)), id + " on a projectile bow skill");
        }
    }

    @Test
    @DisplayName("a skill-specific override only reaches its own skill, even on the right weapon or armour")
    void skillSpecificOnlyOnItsSkill() {
        sockets.put(Material.IRON_AXE, List.of(tier("shadowstep", 1), tier("meteor", 1)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        assertTrue(augments(blink).has(AssassinAugments.SHADOWSTEP));
        assertFalse(augments(blink).has(MageAugments.METEOR), "Meteor is Fire Blast's");
        assertTrue(augments(fireBlast).has(MageAugments.METEOR));
        assertFalse(augments(fireBlast).has(AssassinAugments.SHADOWSTEP), "Shadowstep is Blink's");

        // Another skill class, even one of the same name, role, slot and weapon, is not the target
        final Skill namesake = skill(Skill.class, "Fire Blast", Role.MAGE, SkillType.AXE, SkillTag.PROJECTILE);
        build.add(namesake);
        assertFalse(augments(namesake).has(MageAugments.METEOR));

        sockets.put(Material.LEATHER_CHESTPLATE, List.of(tier("ambush", 1)));
        player.getInventory().setItem(EquipmentSlot.CHEST, new ItemStack(Material.LEATHER_CHESTPLATE));
        assertTrue(augments(backstab).has(AssassinAugments.AMBUSH));
        assertFalse(augments(smokeBomb).has(AssassinAugments.AMBUSH), "Ambush is Backstab's");
    }

    /** A new resolver each time, so nothing is cached between lookups. */
    private AugmentContext augments(Skill skill) {
        return new AugmentResolver(item -> WEAPONS.get(item.getType()),
                item -> sockets.getOrDefault(item.getType(), List.of()),
                (who, held) -> who == player && build.contains(held),
                () -> 0).getAugments(player, skill);
    }

    private void clear() {
        sockets.clear();
        player.getInventory().clear();
    }

    private List<SkillAugmentTier> everyTier() {
        return catalogue.values().stream()
                .flatMap(augment -> java.util.stream.IntStream.rangeClosed(1, augment.getTiers())
                        .mapToObj(tier -> tier(augment.getId(), tier)))
                .toList();
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class));
    }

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
