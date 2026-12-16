package me.mykindos.betterpvp.champions.champions.skills.level;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * A skill's effective level is its build level plus every modifier's bonus, worked out with no server running.
 */
@DisplayName("Effective skill level")
class SkillLevelServiceTest {

    private final Player player = mock(Player.class);
    private final Skill skill = mock(Skill.class);

    @Test
    @DisplayName("is the build level when no modifier adds anything")
    void buildLevelAlone() {
        final SkillLevelService service = new SkillLevelService(Set.of((p, s) -> 0));

        assertEquals(3, service.getEffectiveLevel(player, skill, 3));
    }

    @Test
    @DisplayName("adds the bonus of every modifier, with no cap at the max level")
    void modifiersAddUp() {
        final SkillLevelService service = new SkillLevelService(Set.of((p, s) -> 1, (p, s) -> 2, (p, s) -> 9));

        assertEquals(17, service.getEffectiveLevel(player, skill, 5));
    }

    @Test
    @DisplayName("passes the player and skill to each modifier")
    void modifiersSeeThePlayerAndSkill() {
        final Skill other = mock(Skill.class);
        final SkillLevelService service = new SkillLevelService(Set.of((p, s) -> p == player && s == skill ? 4 : 0));

        assertEquals(5, service.getEffectiveLevel(player, skill, 1));
        assertEquals(1, service.getEffectiveLevel(player, other, 1));
    }

    @Test
    @DisplayName("reads the build level from the skill when it isn't given")
    void buildLevelFromTheSkill() {
        when(skill.getBuildLevel(player)).thenReturn(2);
        final SkillLevelService service = new SkillLevelService(Set.of((p, s) -> 1));

        assertEquals(3, service.getEffectiveLevel(player, skill));
    }

    @Test
    @DisplayName("is 0 for a skill the build doesn't hold, whatever the modifiers add")
    void notEquipped() {
        final SkillLevelService service = new SkillLevelService(Set.of((p, s) -> 5));

        assertEquals(0, service.getEffectiveLevel(player, skill, 0));
    }

    @Test
    @DisplayName("is 0 for a passive in spectator, unless the passive works there")
    void passivesInSpectator() {
        final Skill passive = mock(Skill.class, withSettings().extraInterfaces(PassiveSkill.class));
        when(player.getGameMode()).thenReturn(GameMode.SPECTATOR);
        final SkillLevelService service = new SkillLevelService(Set.of((p, s) -> 1));

        assertEquals(0, service.getEffectiveLevel(player, passive, 2));
        assertEquals(3, service.getEffectiveLevel(player, skill, 2));

        when(((PassiveSkill) passive).enabledInSpectator()).thenReturn(true);
        assertEquals(3, service.getEffectiveLevel(player, passive, 2));
    }

}
