package me.mykindos.betterpvp.champions.champions.skills.types;

public interface EnergyChannelSkill {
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
