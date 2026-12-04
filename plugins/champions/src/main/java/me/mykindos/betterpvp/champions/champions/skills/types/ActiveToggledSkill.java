package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A toggle that stays on until it is toggled off again, draining energy while it runs. Every
 * {@link ActiveToggleSkill} is one. One that runs on interactions implements only this, since
 * {@code ActiveToggleSkill} brings the listeners and the tick its interaction replaces. The costs, the "used" message
 * and the start-cost config read this rather than {@code ActiveToggleSkill}, so the skill reads the same whichever way
 * it runs.
 */
public interface ActiveToggledSkill extends ToggledSkill {
}
