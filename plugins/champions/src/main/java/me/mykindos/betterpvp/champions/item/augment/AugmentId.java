package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;

/**
 * The id of a {@link SkillAugment}, such as {@code bellow}. The catalogue entry and the {@link SkillOverride}s of an
 * augment name it through the same constant, declared next to the entry in its class's {@code <Class>Augments} module
 * or in {@link GenericAugments}, so a misspelt id is a compile error rather than an override that silently binds to
 * nothing.
 * <p>
 * The id is saved on items, in socketable and crystal keys, and names the augment's section of {@code augments.yml}
 * and its translation keys, so it must never change.
 *
 * @param value the id in kebab case
 */
public record AugmentId(@NotNull String value) {

    public AugmentId {
        Preconditions.checkArgument(value.matches("[a-z0-9]+(-[a-z0-9]+)*"), "Augment id %s is not kebab case", value);
    }

    public static @NotNull AugmentId of(@NotNull String value) {
        return new AugmentId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
