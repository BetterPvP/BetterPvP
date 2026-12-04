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
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Barbed Arrows: its config and description. What it does is {@link BarbedArrowsInteraction}.
 */
@Singleton
@SkillTags(SkillTag.DAMAGE)
public class BarbedArrows extends Skill implements PassiveSkill {

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double damageResetTime;
    private int slownessStrength;
    private double slowDuration;

    @Inject
    BarbedArrows(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Barbed Arrows";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component slowness = Translations.component("champions.skill.effect.slowness",
                Component.text(UtilFormat.getRomanNumeral(slownessStrength))).color(NamedTextColor.WHITE);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component damageResetTime = getValueComponent(this::getDamageResetTime, level);
        return Translations.componentLines("champions.skill.ranger.barbed-arrows.description", damage, slowness, slowDuration, damageResetTime);
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    public double getDamageResetTime(int level) {
        return damageResetTime;
    }

    public double getSlowDuration(int level) {
        return slowDuration;
    }

    public int getSlownessStrength(int level) {
        return slownessStrength;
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
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        damageResetTime = getConfig("damageResetTime", 4.0, Double.class);
        slownessStrength = getConfig("slownessStrength", 1, Integer.class);
        slowDuration = getConfig("slowDuration", 1.5, Double.class);
    }
}
