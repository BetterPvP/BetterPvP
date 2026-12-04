package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Replaces how one skill behaves for one player, by swapping the node in that player's chain for the skill's slot.
 * This is the seam the behaviour override framework (CLANS-219) fills from the augments socketed into the player's held
 * weapon or armour ({@code AugmentSkillOverrides}). Bound with {@code @Binds @IntoSet}; the first override that answers
 * wins.
 * <p>
 * Only skills on the interaction system are offered: a skill still on listeners would run its handlers beside any
 * replacement, so it can't be overridden until its role is ported.
 * <p>
 * Overrides are asked again whenever {@link SkillChainProvider} rebuilds a player's loadout: on a build or role change,
 * when their held item or armour changes (which includes a socket change on an item they have on), and when
 * {@link SkillChainProvider#invalidate(Player)} is called. Return the same binding instance for as long as the
 * override applies, or the player's chain is rebuilt each time and anything running in it is cancelled.
 */
@FunctionalInterface
public interface SkillChainOverride {

    /**
     * @param player the player
     * @param skill  the skill in {@code slot} of the player's build
     * @param slot   the slot
     * @param base   the skill's own behaviour, which a generic override may wrap
     * @return the behaviour to use instead of the skill's own for this player, or null to leave it alone
     */
    @Nullable SkillInteractionBinding override(@NotNull Player player, @NotNull Skill skill, @NotNull SkillType slot,
                                               @NotNull SkillInteractionBinding base);
}
