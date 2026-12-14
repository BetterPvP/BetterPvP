package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevels;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The effective level of a skill through every {@link me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelModifier}
 * Champions binds together: the build level, the booster weapon, the skill boost effect and level augments add up,
 * with no cap at the skill's max level (CLANS-224).
 */
@DisplayName("Effective level through every level modifier")
class EffectiveSkillLevelTest {

    private static final int MAX_LEVEL = 5;

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<String, SkillAugmentTier> tiers = new HashMap<>();
    /** Sockets by custom item id, such as {@code booster_axe}. */
    private final Map<String, List<Socketable>> sockets = new HashMap<>();
    private final EffectManager effects = mock(EffectManager.class);

    private final Skill axeSkill = skill(SkillType.AXE);
    private final Skill passive = skill(SkillType.PASSIVE_A);
    private final Set<Skill> build = Set.of(axeSkill, passive);

    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock player;
    private SkillLevelService levels;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        // The skill boost effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(effects.getEffect(eq(player), any())).thenReturn(Optional.empty());
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));

        final AugmentResolver resolver = new AugmentResolver(SkillWeapons::getTypeFrom,
                item -> sockets.getOrDefault(id(item), List.of()),
                (who, skill) -> who == player && build.contains(skill),
                () -> 0);
        // Invalidated in a tick that never ends, so nothing is cached between the steps of a test
        resolver.invalidate(player.getUniqueId());
        final AugmentLevelModifier augments = new AugmentLevelModifier(resolver);
        levels = SkillLevels.standard(effects, augments);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("build level 5 + booster axe 1 + axe boost 2 + four Axe Mastery II 8 is level 16, past the max of 5")
    void everySourceAddsUp() {
        final SkillAugmentTier mastery = tier("axe-mastery", 2);
        sockets.put("booster_axe", List.of(mastery, mastery, mastery, mastery));
        sockets.put("standard_axe", List.of(mastery, mastery, mastery, mastery));
        hold(Material.IRON_AXE, "standard_axe");

        assertEquals(MAX_LEVEL + 8, levels.getEffectiveLevel(player, axeSkill, MAX_LEVEL), "augments alone");

        hold(Material.GOLDEN_AXE, "booster_axe");
        assertEquals(MAX_LEVEL + 1 + 8, levels.getEffectiveLevel(player, axeSkill, MAX_LEVEL), "and the booster");

        boost(2);
        assertEquals(MAX_LEVEL + 1 + 2 + 8, levels.getEffectiveLevel(player, axeSkill, MAX_LEVEL), "and the boost");
    }

    @Test
    @DisplayName("each source counts on its own: a boost with no weapon, a booster with no crystals")
    void eachSourceAlone() {
        boost(3);
        assertEquals(1 + 3, levels.getEffectiveLevel(player, axeSkill, 1), "a boost needs no weapon in hand");

        hold(Material.GOLDEN_AXE, "booster_axe");
        assertEquals(1 + 3 + 1, levels.getEffectiveLevel(player, axeSkill, 1));

        sockets.put("booster_axe", List.of(tier("axe-mastery", 1), tier("sword-mastery", 2)));
        assertEquals(1 + 3 + 1 + 1, levels.getEffectiveLevel(player, axeSkill, 1),
                "Sword Mastery in an axe adds nothing to an axe skill");
    }

    @Test
    @DisplayName("a passive takes Passive Mastery from armour, past its max level, but no booster or boost")
    void passiveTakesOnlyAugments() {
        sockets.put("helmet", List.of(tier("passive-mastery", 1), tier("passive-mastery", 1)));
        sockets.put("boots", List.of(tier("passive-mastery", 1), tier("passive-mastery", 1)));
        sockets.put("booster_axe", List.of(tier("axe-mastery", 2)));
        player.getInventory().setItem(EquipmentSlot.HEAD, custom(Material.LEATHER_HELMET, "helmet"));
        player.getInventory().setItem(EquipmentSlot.FEET, custom(Material.LEATHER_BOOTS, "boots"));
        hold(Material.GOLDEN_AXE, "booster_axe");
        boost(2);

        assertEquals(MAX_LEVEL + 4, levels.getEffectiveLevel(player, passive, MAX_LEVEL));
        assertEquals(1 + 1 + 2 + 2, levels.getEffectiveLevel(player, axeSkill, 1),
                "armour Passive Mastery doesn't reach the axe skill");
    }

    @Test
    @DisplayName("a skill outside the build is level 0, whatever every source would add")
    void notEquippedStaysZero() {
        final Skill other = skill(SkillType.AXE);
        sockets.put("booster_axe", List.of(tier("axe-mastery", 2)));
        hold(Material.GOLDEN_AXE, "booster_axe");
        boost(2);

        assertEquals(0, levels.getEffectiveLevel(player, other, 0));
    }

    private void boost(int amplifier) {
        final Effect boost = mock(Effect.class);
        when(boost.getAmplifier()).thenReturn(amplifier);
        when(effects.getEffect(eq(player), any())).thenReturn(Optional.of(boost));
    }

    private void hold(Material material, String id) {
        player.getInventory().setItemInMainHand(custom(material, id));
    }

    private static ItemStack custom(Material material, String id) {
        final ItemStack item = new ItemStack(material);
        item.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY,
                PersistentDataType.STRING, "core:" + id));
        return item;
    }

    private static String id(ItemStack item) {
        final String key = item.getPersistentDataContainer().get(CoreNamespaceKeys.CUSTOM_ITEM_KEY,
                PersistentDataType.STRING);
        return key == null ? "" : key.split(":")[1];
    }

    private SkillAugmentTier tier(String id, int tier) {
        return tiers.computeIfAbsent(id + "_" + tier,
                key -> new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class)));
    }

    private static Skill skill(SkillType type) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(type.name());
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.getType()).thenReturn(type);
        return skill;
    }
}
