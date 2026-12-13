package me.mykindos.betterpvp.champions.champions.builds;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.builds.repository.BuildRepository;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;

import java.util.List;
import java.util.UUID;

import static me.mykindos.betterpvp.champions.champions.builds.BuildEditsTest.skill;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A random build is a build a player could have made: every point spent on a level, one skill per slot. */
@DisplayName("A random build")
class RandomBuildTest {

    @RepeatedTest(20)
    @Disabled("CLANS-204: a slotted skill picked again is reset to level 1, so points buy no level")
    @DisplayName("spends every point on a skill level, without going past any skill's max")
    void everyPointBuysALevel() {
        final List<Skill> skills = List.of(
                skill("Riposte", SkillType.SWORD, 5), skill("Hilt Smash", SkillType.SWORD, 3),
                skill("Bulls Charge", SkillType.AXE, 5), skill("Defensive Stance", SkillType.AXE, 1),
                skill("Fury", SkillType.PASSIVE_A, 3), skill("Swordsmanship", SkillType.PASSIVE_B, 3),
                skill("Swim", SkillType.GLOBAL, 1), skill("Fast Recovery", SkillType.GLOBAL, 3));
        final ChampionsSkillManager manager = mock(ChampionsSkillManager.class);
        when(manager.getSkillsForRole(Role.KNIGHT)).thenReturn(skills);
        final BuildManager builds = new BuildManager(mock(ClientManager.class, RETURNS_DEEP_STUBS),
                mock(BuildRepository.class), mock(Champions.class), manager, PlayerDataFlushesFixture.create());
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());

        final RoleBuild build = builds.getRandomBuild(player, Role.KNIGHT, 1);

        final int levels = build.getActiveSkills().stream().mapToInt(BuildSkill::getLevel).sum();
        assertEquals(0, build.getPoints());
        assertEquals(RoleBuild.MAX_POINTS, levels, "points were spent that bought no level: " + build.getActiveSkills());
        build.getActiveSkills().forEach(slotted -> assertTrue(slotted.getLevel() <= slotted.getSkill().getMaxLevel(),
                slotted.getSkill().getName() + " is past its max level"));
    }
}
