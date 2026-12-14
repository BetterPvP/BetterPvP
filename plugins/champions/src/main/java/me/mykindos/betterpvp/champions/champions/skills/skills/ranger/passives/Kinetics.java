package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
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
 * Kinetics: its config and description. What it does is {@link KineticsInteraction}.
 */
@Singleton
@SkillTags(SkillTag.MOVEMENT)
public class Kinetics extends Skill implements PassiveSkill {

    public double velocityResetTime;
    public int storedVelocityCount;
    public int storedVelocityCountIncreasePerLevel;
    @Getter
    private double fallDamageLimit;

    @Inject
    Kinetics(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Kinetics";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damageResetTime = getValueComponent(this::getDamageResetTime, level);
        Component storedVelocityCount = getValueComponent(this::getStoredVelocityCount, level, 0);
        return Translations.componentLines("champions.skill.ranger.kinetics.description", damageResetTime, storedVelocityCount);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    public double getDamageResetTime(int level) {
        return velocityResetTime;
    }

    public int getStoredVelocityCount(int level) {
        return storedVelocityCount + ((level - 1) * storedVelocityCountIncreasePerLevel);
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        velocityResetTime = getConfig("damageResetTime", 5.0, Double.class);
        storedVelocityCount = getConfig("storedVelocityCount", 1, Integer.class);
        storedVelocityCountIncreasePerLevel = getConfig("storedVelocityCountIncreasePerLevel", 1, Integer.class);
        fallDamageLimit = getConfig("fallDamageLimit", 4.0, Double.class);
    }
}
