package me.mykindos.betterpvp.core.interaction.state;

import org.jetbrains.annotations.NotNull;

/**
 * A type-safe key for a value kept in the {@link ActorStateStore}: state that belongs to one actor and outlives a
 * single interaction execution or chain, such as a mark, a stack count or the last target hit.
 * <p>
 * Keys compare by name, so give each one a name that is unique across interactions, for example
 * {@code "barbed_arrows:hits"}. Declare keys as constants rather than creating them per use.
 *
 * @param <T> the type of value this key represents
 */
public final class ActorKey<T> {

    private final String name;

    private ActorKey(@NotNull String name) {
        this.name = name;
    }

    /**
     * Create a key.
     *
     * @param name the unique name for this key
     * @param <T>  the value type
     * @return a new actor key
     */
    public static <T> ActorKey<T> of(@NotNull String name) {
        return new ActorKey<>(name);
    }

    @NotNull
    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ActorKey<?> that)) return false;
        return name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return "ActorKey{" + name + "}";
    }
}
