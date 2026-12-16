package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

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

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;

/**
 * Rupture, on right click with an axe: a line of erupting earth that knocks up, slows and hurts each enemy once. Its
 * behaviour is {@link RuptureInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.AREA, SkillTag.DEBUFF})
public class Rupture extends Skill implements CooldownSkill {


    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    @Getter
    private int slowStrength;

    @Inject
    Rupture(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Rupture";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slownessIII = Translations.component("champions.skill.effect.slowness",
                Component.text("III")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.mage.rupture.description", damage, slowDuration, cooldown, slownessIII);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1));
    }

    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 7.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        baseSlowDuration = getConfig("baseSlowDuration", 2.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.5, Double.class);
        slowStrength = getConfig("slowStrength", 3, Integer.class);
    }
}
