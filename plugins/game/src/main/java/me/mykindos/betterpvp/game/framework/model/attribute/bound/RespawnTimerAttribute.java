package me.mykindos.betterpvp.game.framework.model.attribute.bound;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.game.framework.model.attribute.BoundAttribute;
import me.mykindos.betterpvp.game.framework.match.MatchScope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Attribute for configuring the respawn timer.
 */
@MatchScope
public class RespawnTimerAttribute extends BoundAttribute<Double> {

    @Inject
    RespawnTimerAttribute() {
        super("game.respawn-seconds", 10.0);
    }

    @Override
    public boolean isValidValue(Double value) {
        // Must be positive
        return value > 0;
    }

    @Override
    @Nullable
    public Double parseValue(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    @NotNull
    public String formatValue(@NotNull Double value) {
        return value + " seconds";
    }

    @Override
    @NotNull
    public String getInvalidValueMessage(String value) {
        return "Respawn timer must be a positive number.";
    }
}
