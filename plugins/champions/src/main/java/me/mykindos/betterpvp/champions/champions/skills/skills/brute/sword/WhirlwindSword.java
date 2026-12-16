package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Whirlwind Sword: its config and description. What it does is {@link WhirlwindSwordInteraction}.
 */
@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.AREA})
public class WhirlwindSword extends Skill implements CooldownSkill {

    private double baseDistance;
    private double distanceIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;

    @Inject
    WhirlwindSword(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Whirlwind Sword";
    }

    @Override
    public Component[] getDescription(int level) {
        Component distance = getValueComponent(SkillStat.RADIUS, this::getDistance, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.whirlwind-sword.description",
                distance,
                damage,
                cooldown
        );
    }

    public double getDistance(int level) {
        return baseDistance + (level - 1) * distanceIncreasePerLevel;
    }

    public double getDamage(int level) {
        return baseDamage + (level - 1) * damageIncreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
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
        baseDistance = getConfig("baseDistance", 5.0, Double.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 0.0, Double.class);
        baseDamage = getConfig("damage", 3.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
    }
}
