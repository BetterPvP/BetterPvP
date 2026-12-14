package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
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
 * Longshot: its config and description. What it does is {@link LongshotInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Longshot extends Skill implements PassiveSkill {

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseDistance;
    private double distanceDecreasePerLevel;

    @Inject
    Longshot(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Longshot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component distance = getValueComponent(this::getDistance, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        return Translations.componentLines("champions.skill.ranger.longshot.description", distance, damage);
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    public double getDistance(int level) {
        return baseDistance - (distanceDecreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 3, Number.class).doubleValue();
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.5, Number.class).doubleValue();
        baseDistance = getConfig("baseDistance", 24.0, Number.class).doubleValue();
        distanceDecreasePerLevel = getConfig("distanceDecreasePerLevel", 0.0, Number.class).doubleValue();
    }
}