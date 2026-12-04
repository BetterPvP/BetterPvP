package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A skill that is used by toggling it, on a weapon drop. Every {@link ToggleSkill} is one. A toggle that runs on
 * interactions implements only this, since {@code ToggleSkill} is how the listener path activates it. Lore, weapon
 * boosts and augment eligibility read this rather than {@code ToggleSkill}, so a toggle reads the same whichever way
 * it runs.
 */
public interface ToggledSkill {
}
