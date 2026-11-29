package me.mykindos.betterpvp.champions.champions.skills;

import lombok.Value;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;

/**
 * Who may look up another player's skills, and whether skill names in chat show a preview, from {@code config.yml}.
 */
@Value
public class SkillDisplayConfig {

    Rank seeOtherPlayerSkillsRank;
    boolean chatPreview;

    public static SkillDisplayConfig read(ExtendedYamlConfiguration config) {
        return new SkillDisplayConfig(
                Rank.valueOf(config.getOrSaveString("command.skills.seeOtherPlayerSkillsRank", "TRIAL_MOD").toUpperCase()),
                config.getOrSaveBoolean("chat.skill.preview", true));
    }

}
