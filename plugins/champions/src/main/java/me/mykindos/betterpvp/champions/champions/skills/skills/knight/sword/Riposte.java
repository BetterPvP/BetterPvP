package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;


/**
 * Riposte: raise a sword to parry the next melee hit, healing and boosting the next hit. It runs as
 * {@link RiposteInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags({SkillTag.MELEE, SkillTag.DAMAGE, SkillTag.OFFENSIVE, SkillTag.DEFENSIVE, SkillTag.HEALTH})
public class Riposte extends Skill implements CooldownSkill, ChannelledSkill {

    private double baseDuration;

    private double durationIncreasePerLevel;

    private double baseBonusDamageDuration;

    private double bonusDamageDurationIncreasePerLevel;

    private double baseBonusDamage;

    private double bonusDamageIncreasePerLevel;

    private double baseHealing;

    private double healingIncreasePerLevel;

    @Inject
    Riposte(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Riposte";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component healing = getValueComponent(this::getHealing, level);
        Component bonusDamage = getValueComponent(this::getBonusDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.riposte.description",
                duration,
                healing,
                bonusDamage,
                cooldown
        );
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    long getWindowMillis(int level) {
        return (long) (getDuration(level) * 1000);
    }

    public double getBonusDamage(int level) {
        return baseBonusDamage + ((level - 1) * bonusDamageIncreasePerLevel);
    }

    public double getBonusDamageDuration(int level) {
        return baseBonusDamageDuration + ((level - 1) * bonusDamageDurationIncreasePerLevel);
    }

    public double getHealing(int level) {
        return baseHealing + ((level - 1) * healingIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 0.75, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);

        baseBonusDamageDuration = getConfig("baseBonusDamageDuration", 2.0, Double.class);
        bonusDamageDurationIncreasePerLevel = getConfig("bonusDamageDurationIncreasePerLevel", 0.0, Double.class);

        baseBonusDamage = getConfig("baseBonusDamage", 1.0, Double.class);
        bonusDamageIncreasePerLevel = getConfig("bonusDamageIncreasePerLevel", 0.5, Double.class);

        baseHealing = getConfig("baseHealing", 2.5, Double.class);
        healingIncreasePerLevel = getConfig("healingIncreasePerLevel", 2.5, Double.class);
    }
}
