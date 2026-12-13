package me.mykindos.betterpvp.game.framework.model.attribute.bound;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.game.framework.model.attribute.BoundAttribute;
import me.mykindos.betterpvp.game.framework.match.MatchScope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Attribute for configuring the maximum number of players.
 */
@MatchScope
public class MaxPlayersAttribute extends BoundAttribute<Integer> {

    @Inject
    MaxPlayersAttribute() {
        super("game.max-players", 16);
    }

    @Override
    public boolean isValidValue(Integer value) {
        // Must be positive and greater than or equal to required players
        return value > 0;
    }

    @Override
    @Nullable
    public Integer parseValue(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    @NotNull
    public String getInvalidValueMessage(String value) {
        return "Maximum players must be a positive integer.";
    }
}