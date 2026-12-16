package me.mykindos.betterpvp.core.interaction.input;

import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventPriority;
import org.jetbrains.annotations.NotNull;

/**
 * Damage dealt and taken, fired while our {@code DamageEvent} is still being decided rather than at
 * {@link EventPriority#MONITOR} like {@link InteractionInputs#DAMAGE_DEALT} and {@link InteractionInputs#DAMAGE_TAKEN}.
 * <p>
 * A behaviour that ran as a listener at one of these priorities keeps its place in the order when it moves onto
 * interactions: a modifier lands before the listeners after it read the damage, a cancel happens before they run, and
 * an effect is still applied to a hit that a later listener cancels, as it always was. Each input fires only for events
 * not yet cancelled, and sets the same {@code InputMeta} keys as the monitor inputs.
 * <p>
 * Only the actor's own chains (skills) receive these; an item's chain does not, so each damage event costs no item
 * lookups for them. Item abilities keep the monitor inputs.
 */
@Getter
public enum EarlyDamageInputs implements InteractionInput {

    DAMAGE_DEALT_LOW(true, EventPriority.LOW),
    DAMAGE_DEALT_NORMAL(true, EventPriority.NORMAL),
    DAMAGE_DEALT_HIGH(true, EventPriority.HIGH),
    DAMAGE_DEALT_HIGHEST(true, EventPriority.HIGHEST),
    DAMAGE_TAKEN_LOW(false, EventPriority.LOW),
    DAMAGE_TAKEN_NORMAL(false, EventPriority.NORMAL),
    DAMAGE_TAKEN_HIGH(false, EventPriority.HIGH),
    DAMAGE_TAKEN_HIGHEST(false, EventPriority.HIGHEST);

    /** Whether the actor dealt the damage (else it took it). */
    private final boolean dealt;
    private final EventPriority priority;

    EarlyDamageInputs(boolean dealt, @NotNull EventPriority priority) {
        this.dealt = dealt;
        this.priority = priority;
    }

    @Override
    public Component getDisplayName() {
        return (dealt ? InteractionInputs.DAMAGE_DEALT : InteractionInputs.DAMAGE_TAKEN).getDisplayName();
    }

    @Override
    public String getName() {
        return name();
    }

    @Override
    public boolean allowsMultipleRoots() {
        return true;
    }

    /**
     * @param dealt    whether the actor dealt the damage
     * @param priority the priority the input fires at
     * @return the input fired at that priority
     */
    public static @NotNull EarlyDamageInputs of(boolean dealt, @NotNull EventPriority priority) {
        for (EarlyDamageInputs input : values()) {
            if (input.dealt == dealt && input.priority == priority) {
                return input;
            }
        }
        throw new IllegalArgumentException("No damage input at " + priority);
    }
}
