package me.mykindos.betterpvp.champions.champions.skills;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevels;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A skill's level comes from the slot the player's active build for their current class fills with it. A skill of
 * another class, or one the slot doesn't hold, is level 0. Weapon skills gain a level from a booster weapon and from
 * a skill boost; passives gain neither, and stop working in spectator.
 */
@DisplayName("Skill levels from builds")
class SkillLevelTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final BuildManager buildManager = mock(BuildManager.class);
    private final RoleManager roles = mock(RoleManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock player;
    private GamerBuilds builds;
    private TestSkill swordSkill;
    private TestSkill passive;
    private TestSkill global;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The skill boost effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        player = server.addPlayer();
        when(manager.getBuilds()).thenReturn(buildManager);
        when(manager.getRoles()).thenReturn(roles);
        when(manager.getEffects()).thenReturn(effects);
        when(manager.getSkillLevels()).thenReturn(SkillLevels.standard(effects));
        when(effects.getEffect(eq(player), any())).thenReturn(Optional.empty());
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.getGamer().getPlayer()).thenReturn(player);
        builds = new GamerBuilds(client);
        when(buildManager.getObject(player.getUniqueId().toString())).thenReturn(Optional.of(builds));

        swordSkill = new SwordTestSkill(new ExtendedYamlConfiguration());
        passive = new PassiveTestSkill();
        global = new GlobalTestSkill();
        playAs(Role.ASSASSIN);
        final RoleBuild build = new RoleBuild(1, player.getUniqueId(), Role.ASSASSIN, 1);
        build.setSkill(SkillType.SWORD, swordSkill, 2);
        build.setSkill(SkillType.PASSIVE_A, passive, 3);
        build.setSkill(SkillType.GLOBAL, global, 1);
        builds.getBuilds().add(build);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a skill in the active build has the level the build gives it")
    void levelFromTheBuild() {
        assertEquals(2, swordSkill.getLevel(player));
        assertEquals(3, passive.getLevel(player));
        assertEquals(1, global.getLevel(player));
        assertTrue(swordSkill.hasSkill(player));
    }

    @Test
    @DisplayName("playing another class turns the class's skills off, but a global skill follows the class's own build")
    void otherClasses() {
        playAs(Role.KNIGHT);

        assertEquals(0, swordSkill.getLevel(player));
        assertFalse(swordSkill.hasSkill(player));
        // The knight has no build, so the global skill in the assassin build doesn't count either
        assertEquals(0, global.getLevel(player));
    }

    @Test
    @DisplayName("no class, no builds loaded, or a skill the slot doesn't hold, is level 0")
    void nothingToRead() {
        final TestSkill other = new OtherSwordTestSkill();
        assertEquals(0, other.getLevel(player));

        when(roles.getRole(player)).thenReturn(Optional.empty());
        assertEquals(0, swordSkill.getLevel(player));

        when(buildManager.getObject(player.getUniqueId().toString())).thenReturn(Optional.empty());
        playAs(Role.ASSASSIN);
        assertEquals(0, swordSkill.getLevel(player));
    }

    @Test
    @DisplayName("a booster sword adds a level to a sword skill, a plain sword doesn't")
    void boosterWeapons() {
        hold(Material.IRON_SWORD, "standard_sword");
        assertEquals(2, swordSkill.getLevel(player));
        assertTrue(swordSkill.isHolding(player));

        hold(Material.GOLDEN_SWORD, "booster_sword");
        assertEquals(3, swordSkill.getLevel(player));

        // A booster axe doesn't boost a sword skill
        hold(Material.GOLDEN_AXE, "booster_axe");
        assertEquals(2, swordSkill.getLevel(player));
        assertFalse(swordSkill.isHolding(player));
    }

    @Test
    @DisplayName("a skill boost adds its strength on top of the booster")
    void skillBoosts() {
        final Effect boost = mock(Effect.class);
        when(boost.getAmplifier()).thenReturn(2);
        when(effects.getEffect(eq(player), any())).thenReturn(Optional.of(boost));
        hold(Material.GOLDEN_SWORD, "booster_sword");

        assertEquals(5, swordSkill.getLevel(player));
    }

    @Test
    @DisplayName("a passive gains nothing from boosters or boosts")
    void passivesAreNotBoosted() {
        final Effect boost = mock(Effect.class);
        when(boost.getAmplifier()).thenReturn(2);
        when(effects.getEffect(eq(player), any())).thenReturn(Optional.of(boost));
        hold(Material.GOLDEN_SWORD, "booster_sword");

        assertEquals(3, passive.getLevel(player));
    }

    @Test
    @DisplayName("a passive stops working in spectator, a weapon skill doesn't")
    void passivesOffInSpectator() {
        player.setGameMode(GameMode.SPECTATOR);

        assertEquals(0, passive.getLevel(player));
        assertEquals(2, swordSkill.getLevel(player));
    }

    @Test
    @DisplayName("a cooldown drops by its per-level step and reads from the skill's own config path")
    void configPathAndCooldown() {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("skills.assassin.swordskill.cooldown", 12.0);
        config.set("skills.assassin.swordskill.cooldownDecreasePerLevel", 1.5);
        config.set("skills.assassin.swordskill.maxlevel", 3);
        config.set("skills.assassin.swordskill.enabled", false);
        final TestSkill configured = new SwordTestSkill(config);

        assertEquals(12.0, configured.getCooldown(1));
        assertEquals(9.0, configured.getCooldown(3));
        assertEquals(3, configured.getMaxLevel());
        assertFalse(configured.isEnabled());
    }

    private void playAs(Role role) {
        when(roles.getRole(player)).thenReturn(Optional.of(role));
    }

    private void hold(Material material, String weapon) {
        final ItemStack item = new ItemStack(material);
        item.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY,
                PersistentDataType.STRING, "core:" + weapon));
        player.getInventory().setItemInMainHand(item);
    }

    /** A skill whose name, class and slot are fixed, since the base constructor reads its config by name. */
    private abstract class TestSkill extends Skill implements CooldownSkill {

        TestSkill(ExtendedYamlConfiguration config) {
            super(champions(config), manager);
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[0];
        }

        @Override
        public double getBaseCooldown(int level) {
            return cooldown - (level - 1) * cooldownDecreasePerLevel;
        }
    }

    private class SwordTestSkill extends TestSkill {

        SwordTestSkill(ExtendedYamlConfiguration config) {
            super(config);
        }

        @Override
        public String getName() {
            return "Sword Skill";
        }

        @Override
        public Role getClassType() {
            return Role.ASSASSIN;
        }

        @Override
        public SkillType getType() {
            return SkillType.SWORD;
        }
    }

    private final class OtherSwordTestSkill extends SwordTestSkill {

        OtherSwordTestSkill() {
            super(new ExtendedYamlConfiguration());
        }

        @Override
        public String getName() {
            return "Other Sword Skill";
        }
    }

    private final class PassiveTestSkill extends TestSkill implements PassiveSkill {

        PassiveTestSkill() {
            super(new ExtendedYamlConfiguration());
        }

        @Override
        public String getName() {
            return "Passive Skill";
        }

        @Override
        public Role getClassType() {
            return Role.ASSASSIN;
        }

        @Override
        public SkillType getType() {
            return SkillType.PASSIVE_A;
        }
    }

    private final class GlobalTestSkill extends TestSkill {

        GlobalTestSkill() {
            super(new ExtendedYamlConfiguration());
        }

        @Override
        public String getName() {
            return "Global Skill";
        }

        @Override
        public Role getClassType() {
            return null;
        }

        @Override
        public SkillType getType() {
            return SkillType.GLOBAL;
        }
    }

    private static Champions champions(ExtendedYamlConfiguration config) {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(config);
        return champions;
    }
}
