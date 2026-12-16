package me.mykindos.betterpvp.core.interaction;

import com.google.common.base.Preconditions;
import lombok.Getter;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.condition.InteractionCondition;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base implementation of {@link Interaction} providing common functionality.
 */
@Getter
public abstract class AbstractInteraction implements Interaction {

    protected final String name;
    protected final List<InteractionCondition> conditions;
    protected final List<InteractionCondition> startConditions = new ArrayList<>();
    protected final List<InteractionCondition> sustainConditions = new ArrayList<>();

    protected boolean consumesItem = false;

    protected AbstractInteraction(@NotNull String name) {
        Preconditions.checkArgument(!name.isEmpty(), "Name cannot be empty");
        this.name = name;
        this.conditions = new ArrayList<>();
    }

    protected AbstractInteraction(@NotNull String name, @NotNull List<InteractionCondition> conditions) {
        Preconditions.checkArgument(!name.isEmpty(), "Name cannot be empty");
        this.name = name;
        this.conditions = new ArrayList<>(conditions);
    }

    @Override
    public @NotNull List<InteractionCondition> getConditions() {
        return Collections.unmodifiableList(conditions);
    }

    @Override
    public @NotNull List<InteractionCondition> getStartConditions() {
        return Collections.unmodifiableList(startConditions);
    }

    @Override
    public @NotNull List<InteractionCondition> getSustainConditions() {
        return Collections.unmodifiableList(sustainConditions);
    }

    @Override
    public @NotNull InteractionResult execute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                               @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
        // Conditions checked on every run
        InteractionResult.Fail failed = checkAll(getConditions(), actor, context, InteractionResult.FailReason.CONDITIONS);
        if (failed != null) {
            return failed;
        }

        // Start conditions gate the first run only; sustain conditions must keep holding on every later run
        failed = context.has(InputMeta.FIRST_RUN)
                ? checkAll(getStartConditions(), actor, context, InteractionResult.FailReason.CONDITIONS)
                : checkAll(getSustainConditions(), actor, context, InteractionResult.FailReason.INTERRUPTED);
        if (failed != null) {
            return failed;
        }

        // Delegate to subclass implementation
        return doExecute(actor, context, itemInstance, itemStack);
    }

    private static @Nullable InteractionResult.Fail checkAll(@NotNull List<InteractionCondition> conditions,
                                                             @NotNull InteractionActor actor,
                                                             @NotNull InteractionContext context,
                                                             @NotNull InteractionResult.FailReason reason) {
        for (InteractionCondition condition : conditions) {
            ConditionResult result = condition.check(actor, context);
            if (!result.passed()) {
                return new InteractionResult.Fail(reason, result.failureMessage());
            }
        }
        return null;
    }

    /**
     * Perform the actual interaction execution.
     * Called after all conditions have been checked.
     *
     * @param actor        the actor performing the interaction
     * @param context      the interaction context
     * @param itemInstance the item instance (may be null)
     * @param itemStack    the item stack (may be null)
     * @return the result of the interaction
     */
    @NotNull
    protected abstract InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                    @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack);

    /**
     * Add a condition to this interaction.
     *
     * @param condition the condition to add
     */
    protected void addCondition(@NotNull InteractionCondition condition) {
        conditions.add(condition);
    }

    /**
     * Add a condition checked once, on the first run of each execution.
     *
     * @param condition the condition to add
     * @see Interaction#getStartConditions()
     */
    protected void addStartCondition(@NotNull InteractionCondition condition) {
        startConditions.add(condition);
    }

    /**
     * Add a condition that must keep holding on every run after the first. When it fails,
     * the interaction ends as interrupted.
     *
     * @param condition the condition to add
     * @see Interaction#getSustainConditions()
     */
    protected void addSustainCondition(@NotNull InteractionCondition condition) {
        sustainConditions.add(condition);
    }

    /**
     * Set whether this interaction consumes the item.
     *
     * @param consumesItem true if the item should be consumed
     */
    public void setConsumesItem(boolean consumesItem) {
        this.consumesItem = consumesItem;
    }

    @Override
    public boolean consumesItem() {
        return consumesItem;
    }
}
