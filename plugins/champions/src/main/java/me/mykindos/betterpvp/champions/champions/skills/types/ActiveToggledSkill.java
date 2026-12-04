package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A toggle that stays on until it is toggled off again, draining energy while it runs. Its interaction keeps it on and
 * drains it; the costs, the "used" message and the start-cost config read this.
 */
public interface ActiveToggledSkill extends ToggledSkill {

    /**
     * @return the energy it costs to switch on at {@code level}, before the energy stat
     */
    float getEnergyStartCost(int level);
}
