package me.mykindos.betterpvp.champions.champions.skills.interaction;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Told by {@link SkillChainProvider} whenever a player's loadout is invalidated or forgotten, before it is worked out
 * again. A cache kept per player and skill, such as the resolved augments (CLANS-215), clears on the same triggers
 * this way without listening for them itself. Bound with {@code @Binds @IntoSet}.
 */
@FunctionalInterface
public interface SkillChainListener {

    /**
     * @param playerId the unique ID of the player whose loadout changed or who left
     */
    void invalidate(@NotNull UUID playerId);
}
