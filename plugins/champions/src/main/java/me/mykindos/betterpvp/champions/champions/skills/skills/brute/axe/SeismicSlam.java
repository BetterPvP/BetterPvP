package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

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
 * Seismic Slam: its config and description. What it does is {@link SeismicSlamInteraction}.
 */
@Singleton
@SkillTags({SkillTag.CROWD_CONTROL, SkillTag.DAMAGE, SkillTag.MOVEMENT, SkillTag.AREA, SkillTag.OFFENSIVE})
public class SeismicSlam extends Skill implements CooldownSkill {

    private double baseRadius;
    private double radiusIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double bonusDamagePerTenBlocks;

    @Inject
    SeismicSlam(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Seismic Slam";
    }

    @Override
    public Component[] getDescription(int level) {
        Component radius = getValueComponent(SkillStat.RADIUS, this::getRadius, level);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getSlamDamage, level);
        Component bonusDamage = getValueComponent(this::getBonusDamagePerTenBlocks, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.seismic-slam.description",
                radius,
                damage,
                bonusDamage,
                cooldown
        );
    }

    public double getSlamDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getBonusDamagePerTenBlocks(int level) {
        return bonusDamagePerTenBlocks;
    }

    public double getRadius(int level) {
        return baseRadius + (radiusIncreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseRadius = getConfig("baseRadius", 5.5, Double.class);
        radiusIncreasePerLevel = getConfig("radiusIncreasePerLevel", 0.5, Double.class);
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        bonusDamagePerTenBlocks = getConfig("bonusDamagePerTenBlocks", 1.0, Double.class);
    }
}
