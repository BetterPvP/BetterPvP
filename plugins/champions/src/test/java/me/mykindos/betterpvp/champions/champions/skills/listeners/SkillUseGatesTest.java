package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("What stops a player using a skill")
class SkillUseGatesTest {

    private enum Condition { SLOWED, LEVITATING, LIQUID, SILENCED, STUNNED }

    private final Player player = mock(Player.class);

    @Test
    @DisplayName("each condition refuses a skill that does not allow it, with its own message")
    void eachConditionRefuses() {
        assertEquals(Optional.of("champions.skill.slowed"), refusal(EnumSet.of(Condition.SLOWED), skill()));
        assertEquals(Optional.of("champions.skill.levitating"), refusal(EnumSet.of(Condition.LEVITATING), skill()));
        assertEquals(Optional.of("champions.skill.liquid"), refusal(EnumSet.of(Condition.LIQUID), skill()));
        assertEquals(Optional.of("champions.skill.silenced"), refusal(EnumSet.of(Condition.SILENCED), skill()));
        assertEquals(Optional.of("champions.skill.stunned"), refusal(EnumSet.of(Condition.STUNNED), skill()));
        assertEquals(Optional.empty(), refusal(EnumSet.noneOf(Condition.class), skill()));
    }

    @Test
    @DisplayName("a skill that allows a condition is not refused for it")
    void allowedConditions() {
        final IChampionsSkill skill = skill();
        when(skill.canUseWhileSlowed()).thenReturn(true);
        when(skill.canUseWhileLevitating()).thenReturn(true);
        when(skill.canUseInLiquid()).thenReturn(true);
        when(skill.canUseWhileSilenced()).thenReturn(true);
        when(skill.canUseWhileStunned()).thenReturn(true);

        assertEquals(Optional.empty(), refusal(EnumSet.allOf(Condition.class), skill));
    }

    @Test
    @DisplayName("ignoring negative effects lets a skill through silence and stun, but not slowness or liquid")
    void ignoringNegativeEffects() {
        final IChampionsSkill skill = skill();
        when(skill.ignoreNegativeEffects()).thenReturn(true);

        assertEquals(Optional.empty(), refusal(EnumSet.of(Condition.SILENCED, Condition.STUNNED), skill));
        assertEquals(Optional.of("champions.skill.slowed"), refusal(EnumSet.of(Condition.SLOWED), skill));
        assertEquals(Optional.of("champions.skill.liquid"), refusal(EnumSet.of(Condition.LIQUID), skill));
    }

    private Optional<String> refusal(Set<Condition> present, IChampionsSkill skill) {
        return new SkillUseGates(new SkillUseGates.Conditions() {
            @Override
            public boolean slowed(Player player) {
                return present.contains(Condition.SLOWED);
            }

            @Override
            public boolean levitating(Player player) {
                return present.contains(Condition.LEVITATING);
            }

            @Override
            public boolean inLiquid(Player player) {
                return present.contains(Condition.LIQUID);
            }

            @Override
            public boolean silenced(Player player) {
                return present.contains(Condition.SILENCED);
            }

            @Override
            public boolean stunned(Player player) {
                return present.contains(Condition.STUNNED);
            }
        }).refusal(player, skill);
    }

    private static IChampionsSkill skill() {
        return mock(IChampionsSkill.class);
    }
}
