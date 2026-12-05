package me.mykindos.betterpvp.champions.item.augment;

import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Champions' {@code augments.yml}: each augment's values, reroll weight and enabled flag under its id, and the
 * reroll's odds under {@code reroll}. A missing value is saved with its default.
 */
@Value
@CustomLog
public class AugmentsConfig {

    /** The reroll's odds. */
    AugmentReroll.Settings reroll;
    /**
     * Each augment's configured state by id, read as implemented: {@link SkillAugmentRegistry} decides whether it
     * really is.
     */
    Map<String, AugmentState> states;

    /**
     * @param catalogue every augment to read the values of
     */
    public static @NotNull AugmentsConfig read(@NotNull ExtendedYamlConfiguration config,
                                               @NotNull Collection<SkillAugment> catalogue) {
        final Map<String, AugmentState> states = new LinkedHashMap<>();
        for (SkillAugment augment : catalogue) {
            states.put(augment.getId(), AugmentState.read(augment, config, true, path -> log.warn(
                    "Augment value {} goes the other way from its default, which its description can't say, "
                            + "so the default is used", path).submit()));
        }
        return new AugmentsConfig(AugmentReroll.Settings.read(config), Map.copyOf(states));
    }

    /**
     * @return {@code augment}'s configured state, or its declared defaults if the file wasn't read for it
     */
    public @NotNull AugmentState state(@NotNull SkillAugment augment) {
        final AugmentState state = states.get(augment.getId());
        return state != null ? state : AugmentState.defaults(augment);
    }
}
