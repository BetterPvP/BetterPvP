package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A channel that charges up and is used when it is let go. Every {@link ChargeSkill} is one. A charge that runs on
 * interactions implements only this, since {@code ChargeSkill} brings the listeners and the updater its interaction
 * replaces. Lore reads this rather than {@code ChargeSkill}, so a charge shows its "charge" tag whichever way it runs.
 */
public interface ChargedSkill extends ChannelledSkill {
}
