package me.mykindos.betterpvp.champions;

import me.mykindos.betterpvp.champions.champions.commands.KitConfig;
import me.mykindos.betterpvp.champions.champions.skills.SkillDisplayConfig;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The typed configs keep the paths and defaults the {@code @Config} fields used, so existing files read the same.
 */
class ChampionsConfigTest {

    @Test
    void anEmptyFileGetsEveryDefaultWritten() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();

        assertEquals(new ChampionsCombatConfig(false, 6.0, false, true, 1.5, 0.8), ChampionsCombatConfig.read(file));
        assertEquals(new KitConfig(true, 60.0), KitConfig.read(file));
        assertEquals(new SkillDisplayConfig(Rank.TRIAL_MOD, true), SkillDisplayConfig.read(file));

        assertEquals(false, file.getBoolean("combat.crit-arrows"));
        assertEquals(6.0, file.getDouble("combat.arrow-base-damage"));
        assertEquals(false, file.getBoolean("combat.crossbow.disabled"));
        assertEquals(true, file.getBoolean("combat.crossbow.cooldownEnabled"));
        assertEquals(1.5, file.getDouble("combat.crossbow.cooldownDuration"));
        assertEquals(0.8, file.getDouble("damage.multiplier.fall"));
        assertEquals(true, file.getBoolean("command.kit.kitCooldown"));
        assertEquals(60.0, file.getDouble("command.kit.kitCooldownMinutes"));
        assertEquals("TRIAL_MOD", file.getString("command.skills.seeOtherPlayerSkillsRank"));
        assertEquals(true, file.getBoolean("chat.skill.preview"));
    }

    @Test
    void existingValuesAreRead() {
        final ExtendedYamlConfiguration file = new ExtendedYamlConfiguration();
        file.set("combat.crit-arrows", true);
        file.set("combat.arrow-base-damage", 7);
        file.set("combat.crossbow.disabled", true);
        file.set("combat.crossbow.cooldownEnabled", false);
        file.set("combat.crossbow.cooldownDuration", 3);
        file.set("damage.multiplier.fall", 0.5);
        file.set("command.kit.kitCooldown", false);
        file.set("command.kit.kitCooldownMinutes", 30);
        file.set("command.skills.seeOtherPlayerSkillsRank", "admin");
        file.set("chat.skill.preview", false);

        assertEquals(new ChampionsCombatConfig(true, 7.0, true, false, 3.0, 0.5), ChampionsCombatConfig.read(file));
        assertEquals(new KitConfig(false, 30.0), KitConfig.read(file));
        assertEquals(new SkillDisplayConfig(Rank.ADMIN, false), SkillDisplayConfig.read(file));
    }

}
