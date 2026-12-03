package me.mykindos.betterpvp.champions.champions.skills.stat;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * A skill's number is its own value with every modifier applied, then the stat's floor, worked out with no server
 * running.
 */
@DisplayName("Skill stat lookup")
class SkillStatServiceTest {

    private static final double DELTA = 1e-9;

    private final Player player = mock(Player.class);
    private final Skill skill = mock(Skill.class);

    private static SkillStatService service(SkillStatModifier... modifiers) {
        return new SkillStatService(Set.of(modifiers), SkillStatFloors::defaults);
    }

    @Test
    @DisplayName("is the skill's own value when no modifier changes it")
    void unmodified() {
        assertEquals(7.3, service((p, s, stat) -> SkillStatModification.NONE).apply(player, skill, SkillStat.DAMAGE, 7.3), DELTA);
        assertEquals(7.3, SkillStatService.unmodified().apply(player, skill, SkillStat.DAMAGE, 7.3), DELTA);
    }

    @Test
    @DisplayName("is the skill's own value for no player, whatever the modifiers do")
    void noPlayer() {
        assertEquals(4, service((p, s, stat) -> SkillStatModification.increase(1)).apply(null, skill, SkillStat.RADIUS, 4), DELTA);
    }

    @Test
    @DisplayName("adds increases together before multiplying once")
    void increasesAddUp() {
        final SkillStatService service = service(
                (p, s, stat) -> SkillStatModification.increase(0.10),
                (p, s, stat) -> SkillStatModification.increase(0.15));

        assertEquals(12.5, service.apply(player, skill, SkillStat.DAMAGE, 10), DELTA);
    }

    @Test
    @DisplayName("multiplies each reduction separately, so stacking pays off less and less")
    void reductionsMultiply() {
        final SkillStatModifier minusTwentyPercent = (p, s, stat) -> SkillStatModification.multiplier(0.8);
        final SkillStatService service = new SkillStatService(Set.of(
                minusTwentyPercent, (p, s, stat) -> SkillStatModification.multiplier(0.8),
                (p, s, stat) -> SkillStatModification.multiplier(0.8), (p, s, stat) -> SkillStatModification.multiplier(0.8)),
                SkillStatFloors::defaults);

        assertEquals(10 * 0.4096, service.apply(player, skill, SkillStat.COOLDOWN, 10), DELTA);
    }

    @Test
    @DisplayName("adds flats to the base, then applies increases, then multipliers")
    void order() {
        final SkillStatService service = service((p, s, stat) -> new SkillStatModification(2, 0.5, 0.5));

        assertEquals((4 + 2) * 1.5 * 0.5, service.apply(player, skill, SkillStat.DURATION, 4), DELTA);
    }

    @Test
    @DisplayName("passes the player, skill and stat to each modifier")
    void modifiersSeeTheirInput() {
        final Skill other = mock(Skill.class);
        final SkillStatService service = service((p, s, stat) -> p == player && s == skill && stat == SkillStat.ENERGY
                ? SkillStatModification.multiplier(0.5) : SkillStatModification.NONE);

        assertEquals(5, service.apply(player, skill, SkillStat.ENERGY, 10), DELTA);
        assertEquals(10, service.apply(player, other, SkillStat.ENERGY, 10), DELTA);
        assertEquals(10, service.apply(player, skill, SkillStat.COOLDOWN, 10), DELTA);
    }

    @Test
    @DisplayName("never takes a cooldown below its floor, and never takes energy, damage or duration negative")
    void floors() {
        final SkillStatService service = service((p, s, stat) -> SkillStatModification.flat(-100));

        assertEquals(0.1, service.apply(player, skill, SkillStat.COOLDOWN, 8), DELTA);
        assertEquals(0, service.apply(player, skill, SkillStat.ENERGY, 40), DELTA);
        assertEquals(0, service.apply(player, skill, SkillStat.DAMAGE, 6), DELTA);
        assertEquals(0, service.apply(player, skill, SkillStat.DURATION, 3), DELTA);
        assertEquals(0.5, service.apply(player, skill, SkillStat.RADIUS, 5), DELTA);
    }

    @Test
    @DisplayName("reads floors from config")
    void configuredFloors() {
        final SkillStatService service = new SkillStatService(Set.of((p, s, stat) -> SkillStatModification.multiplier(0.01)),
                () -> new SkillStatFloors(Map.of(SkillStat.COOLDOWN, 1.5)));

        assertEquals(1.5, service.apply(player, skill, SkillStat.COOLDOWN, 10), DELTA);
    }

    @Test
    @DisplayName("works out a skill's cooldown and energy for the player who uses it")
    void cooldownAndEnergy() {
        final Skill cooldownSkill = mock(Skill.class, withSettings().extraInterfaces(CooldownSkill.class, EnergySkill.class));
        when(((CooldownSkill) cooldownSkill).getCooldown(3)).thenReturn(10.0);
        when(((EnergySkill) cooldownSkill).getEnergy(3)).thenReturn(40f);
        final SkillStatService service = service((p, s, stat) -> SkillStatModification.multiplier(0.5));

        assertEquals(5, service.getCooldown(player, (CooldownSkill) cooldownSkill, 3), DELTA);
        assertEquals(20, service.getEnergy(player, cooldownSkill, 3), DELTA);
        assertEquals(0, service.getEnergy(player, skill, 3), DELTA);
    }

}
