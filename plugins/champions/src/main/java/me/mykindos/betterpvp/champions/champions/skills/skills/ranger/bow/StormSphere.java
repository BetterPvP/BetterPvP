package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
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
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Storm Sphere: its config and description. What it does is {@link StormSphereInteraction}.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.AREA, SkillTag.DEBUFF, SkillTag.OFFENSIVE})
public class StormSphere extends Skill implements PreparedArrowSkill {

    private double radius;
    private double duration;
    private double increaseDurationPerLevel;
    private double radiusIncreasePerLevel;
    private double burstDuration;

    @Inject
    StormSphere(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Storm Sphere";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component burstDuration = getValueComponent(this::getBurstDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component silences = Translations.component("champions.skill.effect.silences.name").color(NamedTextColor.WHITE);
        Component shocks = Translations.component("champions.skill.effect.shocks.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.storm-sphere.description", radius, duration, burstDuration, cooldown, silences, shocks);
    }

    public double getRadius(int level) {
        return radius + (level - 1) * radiusIncreasePerLevel;
    }

    public double getDuration(int level) {
        return duration + (level - 1) * increaseDurationPerLevel;
    }

    public double getBurstDuration(int level) {
        return burstDuration;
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
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        radius = getConfig("radius", 5.0, Double.class);
        duration = getConfig("duration", 4.0, Double.class);
        increaseDurationPerLevel = getConfig("increaseDurationPerLevel", 0.5, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.0, Double.class);
        burstDuration = getConfig("burstDuration", 1.0, Double.class);
    }
}
