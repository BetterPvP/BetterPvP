package me.mykindos.betterpvp.champions.champions.skills.stat;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A skill reads its numbers for a player, and describes them for a viewer, through the stat lookup.
 */
@DisplayName("A skill's modifiable stats")
class SkillStatHelperTest {

    private static final double DELTA = 1e-9;

    private final Player modified = mock(Player.class);
    private final Player other = mock(Player.class);
    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final TestSkill skill;

    SkillStatHelperTest() {
        // Halves every stat, for one player only
        final SkillStatModifier halve = (p, s, stat) -> p == modified ? SkillStatModification.multiplier(0.5) : SkillStatModification.NONE;
        when(manager.getSkillStats()).thenReturn(new SkillStatService(Set.of(halve), SkillStatFloors::defaults));
        skill = new TestSkill(manager);
    }

    @Test
    @DisplayName("modifies cooldown, energy and any other stat only for the player who has the modifier")
    void modifiesForThePlayer() {
        assertEquals(5, skill.getCooldown(modified, 1), DELTA);
        assertEquals(10, skill.getCooldown(other, 1), DELTA);
        assertEquals(20, skill.getEnergy(modified, 1), DELTA);
        assertEquals(40, skill.getEnergy(other, 1), DELTA);
        assertEquals(3, skill.stat(modified, SkillStat.RADIUS, 6), DELTA);
        assertEquals(6, skill.stat(other, SkillStat.RADIUS, 6), DELTA);
    }

    @Test
    @DisplayName("describes the modified values to the player who has the modifier, and the base values to anyone else")
    void describesForTheViewer() {
        assertEquals("5 | 6", describe(modified));
        assertEquals("10 | 6", describe(other));
        assertEquals("10 | 6", describe(null));
    }

    @Test
    @DisplayName("describes the base values again after a viewer's description is done")
    void viewerDoesNotLeak() {
        describe(modified);
        assertEquals("10 | 6", plain(skill.getDescription(1)));
    }

    @Test
    @DisplayName("leaves every value as the skill gives it when no stat lookup is wired, as in older tests")
    void noService() {
        final TestSkill unwired = new TestSkill(mock(ChampionsManager.class));

        assertEquals(10, unwired.getCooldown(modified, 1), DELTA);
        assertEquals(6, unwired.stat(modified, SkillStat.RADIUS, 6), DELTA);
    }

    private String describe(Player viewer) {
        return plain(skill.getDescription(viewer, 1));
    }

    private static String plain(Component[] lines) {
        return PlainTextComponentSerializer.plainText().serialize(lines[0]);
    }

    private static Champions champions() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        return champions;
    }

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
            // The cooldown is a stat and changes with the viewer; the second value isn't and never does
            return new Component[]{Component.text()
                    .append(getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level, 0))
                    .append(Component.text(" | "))
                    .append(getValueComponent(l -> 6, level, 0))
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
