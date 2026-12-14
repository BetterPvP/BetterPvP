package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Evade: its config and description. What it does is {@link EvadeInteraction}. It was a {@code ChannelSkill}; it is a
 * {@link ChannelledSkill}, so it reads as a channel as before.
 */
@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class Evade extends Skill implements CooldownSkill, ChannelledSkill {

    private double activeBaseDuration;
    private double activeDurationIncreasePerLevel;
    private double baseDamageDelay;
    private double damageDelayIncreasePerLevel;
    private double successBaseCooldown;
    private double successCooldownDecreasePerLevel;
    private double channelTimeCooldownMultiplier;
    private double channelTimeCooldownMultiplierDecreasePerLevel;

    @Inject
    Evade(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Evade";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getActiveDuration, level);
        Component cooldown = getValueComponent(this::getSuccessCooldown, level);
        Component baseCooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.assassin.evade.description",
                duration,
                cooldown,
                baseCooldown
        );
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    public double getActiveDuration(int level) {
        return activeBaseDuration + (level - 1) * activeDurationIncreasePerLevel;
    }

    public double getDamageDelay(int level) {
        return baseDamageDelay + (level - 1) * damageDelayIncreasePerLevel;
    }

    public double getSuccessCooldown(int level) {
        return successBaseCooldown - (level - 1) * successCooldownDecreasePerLevel;
    }

    public double getChannelTimeCooldownMultiplier(int level) {
        return channelTimeCooldownMultiplier - (level - 1) * channelTimeCooldownMultiplierDecreasePerLevel;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1);
    }

    @Override
    public void loadSkillConfig() {
        activeBaseDuration = getConfig("activeBaseDuration", 0.6, Double.class);
        activeDurationIncreasePerLevel = getConfig("activeDurationIncreasePerLevel", 0.0, Double.class);
        baseDamageDelay = getConfig("baseDamageDelay", 0.4, Double.class);
        damageDelayIncreasePerLevel = getConfig("damageDelayIncreasePerLevel", 0.0, Double.class);
        successBaseCooldown = getConfig("successBaseCooldown", 0.8, Double.class);
        successCooldownDecreasePerLevel = getConfig("successCooldownDecreasePerLevel", 0.1, Double.class);
        channelTimeCooldownMultiplier = getConfig("channelTimeCooldownMultiplier", 1.0, Double.class);
        channelTimeCooldownMultiplierDecreasePerLevel = getConfig("channelTimeCooldownMultiplierDecreasePerLevel", 0.0, Double.class);
    }
}
