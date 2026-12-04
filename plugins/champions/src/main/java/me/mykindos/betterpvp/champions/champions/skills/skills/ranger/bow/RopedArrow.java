package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Roped Arrow: the next arrow pulls the ranger to where it lands. Its behaviour is {@link RopedArrowInteraction}.
 */
@Singleton
@Getter
@SkillTags({SkillTag.PROJECTILE, SkillTag.MOVEMENT})
public class RopedArrow extends Skill implements PreparedArrowSkill {

    private double fallDamageLimit;
    private double velocityStrength;

    @Inject
    RopedArrow(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Roped Arrow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.roped-arrow.description", cooldown);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1) * cooldownDecreasePerLevel;
    }

    @Override
    public void loadSkillConfig() {
        fallDamageLimit = getConfig("fallDamageLimit", 8.0, Double.class);
        velocityStrength = getConfig("velocityStrength", 2.0, Double.class);
    }
}
