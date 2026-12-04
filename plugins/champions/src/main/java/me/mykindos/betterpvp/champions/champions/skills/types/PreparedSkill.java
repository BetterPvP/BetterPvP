package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A melee skill that is used by preparing it: a click readies it, and the next hit carries it. Every
 * {@link PrepareSkill} is one. One that runs on interactions implements only this, since {@code PrepareSkill} brings
 * the listener its interaction replaces. The "prepared" message reads this rather than {@code PrepareSkill}, so the
 * skill reads the same whichever way it runs.
 */
public interface PreparedSkill {
}
