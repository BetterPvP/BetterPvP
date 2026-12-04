package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Colossus: its config and description. What it does is {@link ColossusInteraction}.
 */
@Singleton
@SkillTags(SkillTag.UTILITY)
public class Colossus extends Skill implements PassiveSkill {

    private double reductionPerLevel;

    @Inject
    Colossus(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Colossus";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = Component.text(
                UtilFormat.formatNumber(reductionPerLevel * level * 100, 0, true) + "%",
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.brute.colossus.description",
                reduction
        );
    }

    /**
     * @return the share of knockback taken away at {@code level}
     */
    public double getReduction(int level) {
        return reductionPerLevel * level;
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        reductionPerLevel = getConfig("reductionPerLevel", 0.15, Double.class);
    }
}
