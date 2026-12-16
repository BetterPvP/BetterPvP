package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;


import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;


/**
 * Defensive Stance: hold right click with a sword to block hits from the front. It runs as
 * {@link DefensiveStanceInteraction}; this class holds its config and description.
 */
@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class DefensiveStance extends Skill implements CooldownSkill, ChannelledSkill, EnergyChannelSkill {

    private double baseDamage;

    private double damageIncreasePerLevel;

    private double baseDamageReduction;

    private double damageReductionPerLevel;

    @Getter
    private boolean blocksMelee;

    @Getter
    private boolean blocksArrow;

    private double baseFrontalBlockAngle;

    private double frontalBlockAngleIncreasePerLevel;

    @Inject
    DefensiveStance(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Defensive Stance";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = getValueComponent(this::getDamageReduction, level, 100, 0, "%");
        Component damage = getValueComponent(this::getDamage, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.defensive-stance.description",
                reduction,
                damage,
                energy,
                cooldown
        );
    }

    /**
     * Gets the total frontal block angle in degrees
     * @param level
     * @return
     */
    public double getFrontalBlockAngle(int level) {
        return baseFrontalBlockAngle + (frontalBlockAngleIncreasePerLevel * (level - 1));
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + (damageReductionPerLevel * (level - 1));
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
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        baseDamageReduction = getConfig("baseDamageReduction", 100.0, Double.class);
        damageReductionPerLevel = getConfig("damageReductionPerLevel", 0.0, Double.class);
        baseFrontalBlockAngle = getConfig("baseFrontalBlockAngle", 180.0, Double.class);
        frontalBlockAngleIncreasePerLevel = getConfig("frontalBlockAngleIncreasePerLevel", 0.0, Double.class);
        blocksMelee = getConfig("blocksMelee", true, Boolean.class);
        blocksArrow = getConfig("blocksArrow", false, Boolean.class);
    }


}
