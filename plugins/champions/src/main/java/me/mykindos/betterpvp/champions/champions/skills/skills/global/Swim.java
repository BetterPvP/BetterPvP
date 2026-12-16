package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;

/**
 * Swim: its config and description. What it does is {@link SwimInteraction}.
 */
@Singleton
@SkillTags(SkillTag.MOVEMENT)
public class Swim extends Skill implements PassiveSkill, EnergySkill {

    private double internalCooldown;

    @Inject
    Swim(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Swim";
    }

    @Override
    public Component[] getDescription(int level) {
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        return Translations.componentLines(
                "champions.skill.global.swim.description",
                energy
        );
    }

    @Override
    public Role getClassType() {
        return null;
    }

    @Override
    public SkillType getType() {

        return SkillType.GLOBAL;
    }

    double getInternalCooldown() {
        return internalCooldown;
    }

    @Override
    public float getBaseEnergy(int level) {

        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public void loadSkillConfig(){
        internalCooldown = getConfig("internalCooldown", 0.35, Double.class);
    }

}
