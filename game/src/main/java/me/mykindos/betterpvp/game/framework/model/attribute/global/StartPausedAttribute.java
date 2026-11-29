package me.mykindos.betterpvp.game.framework.model.attribute.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.game.framework.model.attribute.GameAttribute;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * Attribute for configuring whether the game starts in a paused state.
 */
@Singleton
public class StartPausedAttribute extends GameAttribute<Boolean> {

    @Inject
    public StartPausedAttribute() {
        super("game.start-paused", false);
    }

    @Override
    public @Nullable Boolean parseValue(String value) {
        if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
            return Boolean.parseBoolean(value);
        }
        return null;
    }

    @Override
    public @NotNull Collection<Boolean> getPossibleValues() {
        return List.of(true, false);
    }
}
