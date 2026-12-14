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

/**
 * Vitality Spores: its config and description. What it does is {@link VitalitySporesInteraction}.
 */
@Singleton
@SkillTags({SkillTag.DEFENSIVE, SkillTag.HEALTH})
public class VitalitySpores extends Skill implements PassiveSkill {

    private double sporeRemovalTime;
    private int maxSporeCharges;
    private int maxSporeChargesIncreasePerLevel;
    private double healing;
    private double healingIncreasePerLevel;

    @Inject
    VitalitySpores(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Vitality Spores";
    }

    @Override
    public Component[] getDescription(int level) {
        Component sporeRemovalTime = getValueComponent(this::getSporeRemovalTime, level);
        Component healing = getValueComponent(SkillStat.HEALING, this::getHealing, level);
        Component maxSporeCharges = getValueComponent(this::getMaxSporeCharges, level, 0);
        return Translations.componentLines("champions.skill.ranger.vitality-spores.description", sporeRemovalTime, healing, maxSporeCharges);
    }

    public double getSporeRemovalTime(int level) {
        return sporeRemovalTime;
    }

    public double getHealing(int level) {
        return healing + ((level - 1) * healingIncreasePerLevel);
    }

    public int getMaxSporeCharges(int level) {
        return maxSporeCharges + ((level - 1) * maxSporeChargesIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }


    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        maxSporeCharges = getConfig("maxSporeCharges", 2, Integer.class);
        maxSporeChargesIncreasePerLevel = getConfig("maxSporeChargesIncreasePerLevel", 1, Integer.class);
        sporeRemovalTime = getConfig("sporeRemovalTime", 10.0, Double.class);
        healingIncreasePerLevel = getConfig("healingIncreasePerLevel", 0.5, Double.class);
        healing = getConfig("healing", 2.0, Double.class);
    }
}