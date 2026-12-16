package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Wind Dagger: its config and description. What it does is {@link WindDaggerInteraction}.
 */
@Singleton
@Getter
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class WindDagger extends Skill implements CooldownSkill {

    private double baseDamage;
    private double damagePerLevel;
    private double baseCooldownReduction;
    private double cooldownReductionPerLevel;
    private double duration;
    private double hitboxSize;
    private double speed;

    @Inject
    WindDagger(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Wind Dagger";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldownReduction = getValueComponent(this::getCooldownReduction, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.wind-dagger.description", duration, damage, cooldownReduction, cooldown);
    }

    public double getDuration(int level) {
        return duration;
    }

    public double getDamage(int level) {
        return baseDamage + (damagePerLevel * (level - 1));
    }

    public double getCooldownReduction(int level) {
        return baseCooldownReduction + (cooldownReductionPerLevel * (level - 1));
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 5.0, Double.class);
        damagePerLevel = getConfig("damagePerLevel", 1.0, Double.class);
        speed = getConfig("speed", 2.0, Double.class);
        duration = getConfig("duration", 1.0, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.6, Double.class);
        baseCooldownReduction = getConfig("baseCooldownReduction", 1.5, Double.class);
        cooldownReductionPerLevel = getConfig("cooldownReductionPerLevel", 0.5, Double.class);
    }
}