package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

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
 * Blood Barrier: its config and description. What it does is {@link BloodBarrierInteraction}.
 */
@Singleton
@SkillTags({SkillTag.BUFF, SkillTag.DEFENSIVE, SkillTag.HEALTH, SkillTag.TEAM})
public class BloodBarrier extends Skill implements CooldownSkill {

    private double baseDuration;

    private double durationIncreasePerLevel;
    private double baseRange;
    private double rangeIncreasePerLevel;
    private double baseDamageReduction;
    private double damageReductionPerLevel;
    private int baseNumAttacksToReduce;
    private int numAttacksToReducePerLevel;

    private double baseHealthReduction;
    private double healthReductionDecreasePerLevel;
    private double baseHealthReductionPerPlayerAffected;
    private double healthReductionPerPlayerAffectedDecreasePerLevel;

    @Inject
    BloodBarrier(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Blood Barrier";
    }

    @Override
    public Component[] getDescription(int level) {
        Component range = getValueComponent(SkillStat.RADIUS, this::getRange, level);
        Component numAttacks = getValueComponent(this::numAttacksToReduce, level, 0);
        Component damageReduction = getValueComponent(this::getDamageReduction, level, 0);
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component healthReduction = getValueComponent(this::getHealthReduction, level);
        Component healthReductionPerPlayer = getValueComponent(this::getHealthReductionPerPlayerAffected, level);
        return Translations.componentLines("champions.skill.warlock.blood-barrier.description", range, numAttacks, damageReduction, duration, cooldown, healthReduction, healthReductionPerPlayer);
    }

    public double getHealthReduction(int level) {
        return baseHealthReduction - ((level - 1) * healthReductionDecreasePerLevel);
    }

    public double getHealthReductionPerPlayerAffected(int level) {
        return baseHealthReductionPerPlayerAffected - ((level - 1) * healthReductionPerPlayerAffectedDecreasePerLevel);
    }

    public int numAttacksToReduce(int level) {
        return baseNumAttacksToReduce + ((level - 1) * numAttacksToReducePerLevel);
    }

    public double getRange(int level) {
        return baseRange + ((level - 1) * rangeIncreasePerLevel);
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + ((level - 1) * damageReductionPerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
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
        baseRange = getConfig("baseRange", 8.0, Double.class);
        rangeIncreasePerLevel = getConfig("rangeIncreasePerLevel", 1.0, Double.class);

        baseHealthReduction = getConfig("baseHealthReduction", 10.0, Double.class);
        healthReductionDecreasePerLevel = getConfig("healthReductionDecreasePerLevel", 1.0, Double.class);

        baseHealthReductionPerPlayerAffected = getConfig("baseHealthReductionPerPlayerAffected", 1.5, Double.class);
        healthReductionPerPlayerAffectedDecreasePerLevel = getConfig("healthReductionPerPlayerAffectedDecreasePerLevel", 0.0, Double.class);

        baseDuration = getConfig("baseDuration", 15.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 5.0, Double.class);

        baseDamageReduction = getConfig("damageReduction", 30.0, Double.class);
        damageReductionPerLevel = getConfig("damageReductionPerLevel", 0.0, Double.class);

        baseNumAttacksToReduce = getConfig("baseNumAttacksToReduce", 3, Integer.class);
        numAttacksToReducePerLevel = getConfig("numAttacksToReducePerLevel", 0, Integer.class);
    }
}
