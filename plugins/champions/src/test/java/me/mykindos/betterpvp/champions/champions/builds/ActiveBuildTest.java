package me.mykindos.betterpvp.champions.champions.builds;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@DisplayName("A role with builds but no active one")
class ActiveBuildTest {

    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final GamerBuilds builds = builds();
    private final RoleBuild first = new RoleBuild(7, id, Role.KNIGHT, 1);
    private final RoleBuild second = new RoleBuild(7, id, Role.KNIGHT, 2);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        when(player.getUniqueId()).thenReturn(id);
        // Neither build is marked active
        builds.getBuilds().add(second);
        builds.getBuilds().add(first);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("uses its first build")
    void usesItsFirstBuild() {
        assertSame(first, builds.getActiveBuild(Role.KNIGHT));
    }

    @Test
    @DisplayName("loading marks its first build active, to be saved")
    void loadingMarksItsFirstBuildActive() {
        assertEquals(List.of(first), builds.activateMissingBuilds());
        assertTrue(first.isActive());
        assertFalse(second.isActive());
        assertSame(first, builds.getActiveBuilds().get(Role.KNIGHT.getName()));
    }

    @Test
    @DisplayName("a skill can check whether the player has it")
    void aSkillCanCheckWhetherThePlayerHasIt() {
        final ChampionsManager championsManager = mock(ChampionsManager.class);
        final BuildManager buildManager = mock(BuildManager.class);
        when(buildManager.getObject(id.toString())).thenReturn(Optional.of(builds));
        when(championsManager.getBuilds()).thenReturn(buildManager);
        final RoleManager roleManager = mock(RoleManager.class);
        when(roleManager.getRole(player)).thenReturn(Optional.of(Role.KNIGHT));
        when(championsManager.getRoles()).thenReturn(roleManager);
        final KnightSword skill = new KnightSword(championsManager);
        first.setSkill(SkillType.SWORD, skill, 1);

        assertTrue(skill.hasSkill(player));
    }

    @Test
    @DisplayName("equipping a build makes it the active one")
    void equippingABuildMakesItTheActiveOne() {
        assertTrue(BuildEdits.equip(player, builds, Role.KNIGHT, 2));

        assertTrue(second.isActive());
        assertFalse(first.isActive());
        assertSame(second, builds.getActiveBuild(Role.KNIGHT));
    }

    private GamerBuilds builds() {
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getPlayer()).thenReturn(player);
        final Client client = mock(Client.class);
        when(client.getGamer()).thenReturn(gamer);
        return new GamerBuilds(client);
    }

    private static final class KnightSword extends Skill {

        KnightSword(ChampionsManager championsManager) {
            super(champions(), championsManager);
        }

        @Override
        public String getName() {
            return "Knight Sword";
        }

        @Override
        public Component[] getDescription(int level) {
            return new Component[0];
        }

        @Override
        public Role getClassType() {
            return Role.KNIGHT;
        }

        @Override
        public SkillType getType() {
            return SkillType.SWORD;
        }

        private static Champions champions() {
            final Champions champions = mock(Champions.class);
            when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
            return champions;
        }

    }

}
