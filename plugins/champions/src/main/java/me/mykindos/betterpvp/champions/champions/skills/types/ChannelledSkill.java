package me.mykindos.betterpvp.champions.champions.skills.types;

/**
 * A skill that is used by channelling it: held for as long as it lasts. Every {@link ChannelSkill} is one. A channel
 * that runs on interactions implements only this, since {@code ChannelSkill} brings the listeners its interaction
 * replaces. Lore, the "used" message and augment eligibility read this rather than {@code ChannelSkill}, so a channel
 * reads the same whichever way it runs.
 */
public interface ChannelledSkill {
}
