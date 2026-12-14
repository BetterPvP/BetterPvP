package me.mykindos.betterpvp.champions.champions.skills.skills.global;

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
 * Break Fall: its config and description. What it does is {@link BreakFallInteraction}.
 */
@Singleton
@SkillTags(SkillTag.BUFF)
public class BreakFall extends Skill implements PassiveSkill {

    private double baseDamageReduction;

    private double damageReductionIncreasePerLevel;

    @Inject
    BreakFall(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Break Fall";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = getValueComponent(this::getDamageReduction, level);
        return Translations.componentLines(
                "champions.skill.global.break-fall.description",
                reduction
        );
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + (damageReductionIncreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return null;
    }

    @Override
    public SkillType getType() {

        return SkillType.GLOBAL;
    }

    @Override
    public void loadSkillConfig() {
        baseDamageReduction = getConfig("baseDamageReduction", 3.0, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 3.0, Double.class);
    }
}
