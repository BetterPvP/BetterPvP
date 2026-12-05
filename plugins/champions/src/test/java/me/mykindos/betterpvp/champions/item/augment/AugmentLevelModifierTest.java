package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevels;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.components.champions.Role;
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
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * Level augments (CLANS-216): Sword, Axe and Bow Mastery add levels to the held weapon's skill, Passive Mastery to both
 * passives, adding up over copies and past the skill's max level.
 */
@DisplayName("Level augments")
class AugmentLevelModifierTest {

    private static final Map<Material, SkillType> WEAPONS = Map.of(
            Material.IRON_SWORD, SkillType.SWORD, Material.IRON_AXE, SkillType.AXE, Material.BOW, SkillType.BOW);

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<Material, List<Socketable>> sockets = new EnumMap<>(Material.class);
    private final Map<String, SkillAugmentTier> tiers = new HashMap<>();

    private final Skill staticLazer = skill("Static Lazer", SkillType.SWORD);
    private final Skill fireBlast = skill("Fire Blast", SkillType.AXE);
    private final Skill napalm = skill("Napalm Arrow", SkillType.BOW);
    private final Skill backstab = skill("Backstab", SkillType.PASSIVE_B);
    private final Skill smokeBomb = skill("Smoke Bomb", SkillType.PASSIVE_A);
    private final Set<Skill> build = Set.of(staticLazer, fireBlast, napalm, backstab, smokeBomb);

    private PlayerMock player;
    private AugmentLevelModifier modifier;
    private SkillLevelService levels;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        final AugmentResolver resolver = new AugmentResolver(item -> WEAPONS.get(item.getType()),
                item -> sockets.getOrDefault(item.getType(), List.of()),
                (who, skill) -> who == player && build.contains(skill),
                () -> 0);
        // Invalidated in a tick that never ends, so nothing is cached between the steps of a test
        resolver.invalidate(player.getUniqueId());
        modifier = new AugmentLevelModifier(resolver);
        levels = SkillLevels.of(modifier);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("four +2 Axe Mastery crystals on a held axe raise the axe skill by 8 levels, past its max level")
    void fourAxeMasteriesAddEight() {
        sockets.put(Material.IRON_AXE, List.of(tier("axe-mastery", 2), tier("axe-mastery", 2),
                tier("axe-mastery", 2), tier("axe-mastery", 2)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));

        assertEquals(8, modifier.getBonusLevels(player, fireBlast));
        assertEquals(13, levels.getEffectiveLevel(player, fireBlast, 5), "no cap at the max level of 5");
        assertEquals(0, modifier.getBonusLevels(player, staticLazer), "the sword skill reads no axe");
    }

    @Test
    @DisplayName("tiers and copies add up, and only while the weapon is held")
    void tiersAddUpWhileHeld() {
        sockets.put(Material.IRON_SWORD, List.of(tier("sword-mastery", 1), tier("sword-mastery", 2),
                tier("swiftness", 1)));
        sockets.put(Material.BOW, List.of(tier("bow-mastery", 1), tier("axe-mastery", 2)));

        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        assertEquals(3, modifier.getBonusLevels(player, staticLazer), "a stat augment adds no levels");

        player.getInventory().setItemInMainHand(new ItemStack(Material.BOW));
        assertEquals(0, modifier.getBonusLevels(player, staticLazer), "the sword's crystals left with it");
        assertEquals(1, modifier.getBonusLevels(player, napalm), "Axe Mastery does nothing for a bow skill");
    }

    @Test
    @DisplayName("Passive Mastery raises both passives, from every worn piece, and no active skill")
    void passiveMastery() {
        sockets.put(Material.LEATHER_HELMET, List.of(tier("passive-mastery", 1)));
        sockets.put(Material.LEATHER_BOOTS, List.of(tier("passive-mastery", 1), tier("sword-mastery", 2)));
        player.getInventory().setItem(EquipmentSlot.HEAD, new ItemStack(Material.LEATHER_HELMET));
        player.getInventory().setItem(EquipmentSlot.FEET, new ItemStack(Material.LEATHER_BOOTS));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));

        assertEquals(2, modifier.getBonusLevels(player, backstab));
        assertEquals(2, modifier.getBonusLevels(player, smokeBomb));
        assertEquals(0, modifier.getBonusLevels(player, staticLazer), "armour crystals don't reach active skills");
    }

    @Test
    @DisplayName("a skill outside the active build gains nothing")
    void notInBuild() {
        final Skill other = skill("Bulls Charge", SkillType.AXE);
        sockets.put(Material.IRON_AXE, List.of(tier("axe-mastery", 2)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));

        assertEquals(0, modifier.getBonusLevels(player, other));
        assertEquals(0, levels.getEffectiveLevel(player, other, 0));
    }

    @Test
    @DisplayName("past the max level, the cooldown and energy floors hold")
    void floorsHoldPastMaxLevel() {
        sockets.put(Material.IRON_AXE, List.of(tier("axe-mastery", 2), tier("axe-mastery", 2),
                tier("axe-mastery", 2), tier("axe-mastery", 2)));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        final int level = levels.getEffectiveLevel(player, fireBlast, 5);

        // 10s at level 1, 1s less per level, so 2s left at 9 and -2s at 13 before the floor
        final CooldownSkill cooldown = mock(CooldownSkill.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
        when(cooldown.getBaseCooldown(anyInt())).thenAnswer(call -> 10.0 - ((int) call.getArgument(0) - 1));
        // 40 energy at level 1, 5 less per level, so -20 at 13 before the floor
        final EnergySkill energy = mock(EnergySkill.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
        when(energy.getBaseEnergy(anyInt())).thenAnswer(call -> 40f - 5f * ((int) call.getArgument(0) - 1));

        assertEquals(13, level);
        assertEquals(0.1, cooldown.getCooldown(level), 1e-9);
        assertTrue(cooldown.getCooldown(level) > 0, "a cooldown never reaches 0");
        assertEquals(4f, energy.getEnergy(level), 1e-6, "a tenth of the level 1 cost");
    }

    /** One socketable per augment and tier, as the registry keeps them. */
    private SkillAugmentTier tier(String id, int tier) {
        return tiers.computeIfAbsent(id + "_" + tier,
                key -> new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class)));
    }

    private static Skill skill(String name, SkillType type) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getClassType()).thenReturn(Role.MAGE);
        when(skill.getType()).thenReturn(type);
        return skill;
    }
}
