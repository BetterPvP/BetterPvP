package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Disengage: its config and description. What it does is {@link DisengageInteraction}.
 */
@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.DEFENSIVE})
public class Disengage extends Skill implements CooldownSkill, ChannelledSkill {

    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    private double baseChannelDuration;
    private double channelDurationIncreasePerLevel;
    @Getter
    private int slowStrength;

    @Inject
    Disengage(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Disengage";
    }

    @Override
    public Component[] getDescription(int level) {
        Component channelDuration = getValueComponent(this::getChannelDuration, level);
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slownessIV = Translations.component("champions.skill.effect.slowness",
                Component.text("IV")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.disengage.description", channelDuration, slowDuration, cooldown, slownessIV);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getChannelDuration(int level) {
        return baseChannelDuration + ((level - 1) * channelDurationIncreasePerLevel);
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
    public double getBaseCooldown(int level) {

        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseSlowDuration = getConfig("baseSlowDuration", 2.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 1.0, Double.class);

        baseChannelDuration = getConfig("baseChannelDuration", 1.0, Double.class);
        channelDurationIncreasePerLevel = getConfig("channelDurationincreasePerLevel", 0.0, Double.class);

        slowStrength = getConfig("slowStrength", 4, Integer.class);
    }
}
