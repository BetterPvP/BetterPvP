package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;

import net.kyori.adventure.text.Component;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Inferno, a channel on right click with a sword: while the mage holds it, it sprays flames that set enemies alight
 * and hurt them. Its behaviour is {@link InfernoInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.OFFENSIVE, SkillTag.FIRE})
public class Inferno extends Skill implements ChannelledSkill, EnergyChannelSkill {

    private double baseFireDuration;

    private double fireDurationIncreasePerLevel;

    private double baseDamage;

    private double damageIncreasePerLevel;

    @Getter
    private double immuneTime;

    @Inject
    Inferno(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Inferno";
    }

    @Override
    public Component[] getDescription(int level) {
        Component fireDuration = getValueComponent(SkillStat.DURATION, this::getFireDuration, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergyPerSecond, level);
        return Translations.componentLines("champions.skill.mage.inferno.description", fireDuration, damage, energy);
    }

    public double getFireDuration(int level) {
        return baseFireDuration + ((level - 1) * fireDurationIncreasePerLevel);
    }


    private float getEnergyPerSecond(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    @Override
    public float getBaseEnergy(int level) {
        return energy;
    }


    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void loadSkillConfig() {
        baseFireDuration = getConfig("baseFireDuration", 2.5, Double.class);
        fireDurationIncreasePerLevel = getConfig("fireDurationIncreasePerLevel", 0.25, Double.class);
        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        immuneTime = getConfig("immuneTime", 0.45, Double.class);

    }

}
