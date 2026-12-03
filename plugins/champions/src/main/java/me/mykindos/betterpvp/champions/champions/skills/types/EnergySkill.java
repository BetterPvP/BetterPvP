package me.mykindos.betterpvp.champions.champions.skills.types;

import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;

public interface EnergySkill extends IChampionsSkill {

    /**
     * @return the energy cost at {@code level}, before the floor
     */
    float getBaseEnergy(int level);

    /**
     * @return the energy cost at {@code level}, never below its {@link SkillValueFloors#energy floor}
     */
    default float getEnergy(int level) {
        return SkillValueFloors.energy(getBaseEnergy(level), getBaseEnergy(1));
    }

}
