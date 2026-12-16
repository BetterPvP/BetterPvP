package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What one {@link SkillAugment} is on this server right now: its values as configured in {@code augments.yml}, its
 * reroll weight, whether it is enabled and whether its behaviour is in the game. The augment itself never changes;
 * {@link SkillAugmentRegistry} reads a new state on reload and swaps it in whole, so a reader never sees half a
 * reload.
 *
 * @param augment      the augment this is the state of
 * @param tierValues   every value of each tier, the outer list by tier from I, the inner in declaration order
 * @param rerollWeight how likely the reroll and identifying an unidentified augment are to give it, relative to the
 *                     other augments of the same rarity
 * @param enabled      whether the server has it switched on
 * @param implemented  whether what it does exists in the game. A behaviour override is only implemented once a
 *                     {@link SkillOverride} is bound for it (see {@link SkillAugmentRegistry})
 */
public record AugmentState(@NotNull SkillAugment augment, @NotNull List<List<Double>> tierValues, int rerollWeight,
                           boolean enabled, boolean implemented) {

    public AugmentState {
        Preconditions.checkArgument(tierValues.size() == augment.getTiers(), "Augment %s needs values for %s tiers",
                augment.getId(), augment.getTiers());
        tierValues = tierValues.stream().map(List::copyOf).toList();
    }

    /**
     * @return {@code augment} as declared: every value at its default, its default reroll weight, enabled and
     * implemented
     */
    public static @NotNull AugmentState defaults(@NotNull SkillAugment augment) {
        final List<List<Double>> values = new ArrayList<>(augment.getTiers());
        for (int tier = 1; tier <= augment.getTiers(); tier++) {
            values.add(augment.defaultValues(tier));
        }
        return new AugmentState(augment, values, augment.getDefaultRerollWeight(), true, true);
    }

    /**
     * Reads the tunable parts of {@code augment} from {@code config}, saving the defaults of any that are missing. A
     * configured value its description can't express (see {@link AugmentValue#accepts(double)}) is left at its
     * default.
     *
     * @param implemented whether the augment's behaviour exists in the game
     * @param rejected    told the config path of each value left at its default for that reason
     */
    public static @NotNull AugmentState read(@NotNull SkillAugment augment, @NotNull ExtendedYamlConfiguration config,
                                             boolean implemented, @NotNull Consumer<String> rejected) {
        final String id = augment.getId();
        final boolean enabled = config.getOrSaveObject(id + ".enabled", true, Boolean.class);
        final int rerollWeight = config.getOrSaveObject(id + ".reroll-weight", augment.getDefaultRerollWeight(),
                Integer.class);
        final List<AugmentValue> declared = augment.getValues();
        final List<List<Double>> values = new ArrayList<>(augment.getTiers());
        for (int tier = 1; tier <= augment.getTiers(); tier++) {
            final List<Double> ofTier = new ArrayList<>(declared.size());
            for (AugmentValue value : declared) {
                final String path = id + ".tiers." + augment.configTier(tier) + "." + value.name();
                final double configured = config.getOrSaveObject(path, value.defaultAt(tier), Double.class);
                if (value.accepts(configured)) {
                    ofTier.add(configured);
                } else {
                    ofTier.add(value.defaultAt(tier));
                    rejected.accept(path);
                }
            }
            values.add(ofTier);
        }
        return new AugmentState(augment, values, rerollWeight, enabled, implemented);
    }

    /**
     * @return the value {@code key} at {@code tier}
     * @throws IllegalArgumentException if the augment doesn't declare {@code key}
     */
    public double value(@NotNull AugmentValueKey key, int tier) {
        return values(tier).get(augment.valueIndex(key));
    }

    /**
     * @return every value at {@code tier}, in the order they are declared
     */
    public @NotNull List<Double> values(int tier) {
        Preconditions.checkArgument(tier >= 1 && tier <= tierValues.size(), "Augment %s has no tier %s",
                augment.getId(), tier);
        return tierValues.get(tier - 1);
    }

    /**
     * @return whether players can get this augment: it is enabled and does something. A crystal of an augment that
     * isn't obtainable never comes out of a reroll and is refused at the Imbuement Pedestal; staff can still give it.
     */
    public boolean obtainable() {
        return enabled && implemented;
    }

    /**
     * @return this state with {@code implemented} in place of its own
     */
    public @NotNull AugmentState withImplemented(boolean implemented) {
        return new AugmentState(augment, tierValues, rerollWeight, enabled, implemented);
    }
}
