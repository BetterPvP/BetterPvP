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
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

/**
 * Farshot: its config and description. What it does is {@link FarshotInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Farshot extends Skill implements PassiveSkill {

    private double baseMaxDamage;
    private double maxDamageIncreasePerLevel;
    private double minDamage;
    private double maxDistance;
    private double deathMessageThreshold;


    @Inject
    Farshot(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Farshot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component minDamage = getValueComponent(this::getMinDamage, level);
        Component maxDamage = getValueComponent(SkillStat.DAMAGE, this::getMaxDamage, level);
        Component maxDistance = getValueComponent(this::getMaxDistance, level);
        return Translations.componentLines("champions.skill.ranger.farshot.description", minDamage, maxDamage, maxDistance);
    }

    public double getMaxDamage(int level) {
        return baseMaxDamage + ((level - 1) * maxDamageIncreasePerLevel);
    }

    public double getMinDamage(int level) {
        return minDamage;
    }

    public double getDeathMessageThreshold() {
        return deathMessageThreshold;
    }

    public double getMaxDistance(int level){
        return maxDistance;
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    public static double horizontalOffset(Location loc1, Location loc2) {
        double deltaX = loc1.getX() - loc2.getX();
        double deltaZ = loc1.getZ() - loc2.getZ();
        return Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseMaxDamage = getConfig("baseMaxDamage", 11.0, Double.class);
        maxDamageIncreasePerLevel = getConfig("maxDamageIncreasePerLevel", 2.0, Double.class);
        minDamage = getConfig("minDamage", 2.0, Double.class);
        maxDistance = getConfig("maxDistance", 40.0, Double.class);
        deathMessageThreshold = getConfig("deathMessageThreshold", 24.0, Double.class);
    }
}