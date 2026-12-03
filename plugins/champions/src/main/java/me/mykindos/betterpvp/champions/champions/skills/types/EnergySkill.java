package me.mykindos.betterpvp.champions.champions.skills.types;

import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;

public interface EnergySkill extends IChampionsSkill {

    /**
     * @return the energy cost at {@code level}, before the floor
     */
    float getBaseEnergy(int level);

    /**
     * @return the energy cost at {@code level}, never below a tenth of its level 1 cost, since levels have no cap
     */
    default float getEnergy(int level) {
        return Math.max(getBaseEnergy(level), getBaseEnergy(1) * 0.1f);
    }

}
