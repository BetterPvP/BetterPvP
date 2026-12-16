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

/**
 * Fortify: its config and description. What it does is {@link FortifyInteraction}.
 */
@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class Fortify extends Skill implements PassiveSkill {

    public int base;
    public int increasePerLevel;

    @Inject
    Fortify(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Fortify";
    }

    @Override
    public Component[] getDescription(int level) {
        Component percent = getValueComponent(this::getPercent, level, 1, 0, "%");
        return Translations.componentLines(
                "champions.skill.brute.fortify.description",
                percent
        );
    }

    /**
     * @return the percentage less damage the brute takes and deals at {@code level}
     */
    public int getPercent(int level) {
        return (base + (level - 1) * increasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        base = getConfig("base", 10, Integer.class);
        increasePerLevel = getConfig("increasePerLevel", 10, Integer.class);
    }
}
