package me.mykindos.betterpvp.champions.champions.skills.interaction;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.condition.InteractionCondition;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A skill's behaviour with something changed around it: the base for <i>generic</i> behaviour overrides (CLANS-219),
 * which change how every skill with a tag works rather than rewriting one, such as Echo casting the skill again a
 * second later. It runs in place of the base interaction in one player's chain, and by default does exactly what the
 * base does: every hook ({@link #beforeCosts}, {@link #payCosts}, {@link #start}, {@link #tick}, {@link #end}, {@link #blockingItem}),
 * the base's conditions and its background interactions are the base's. A subclass overrides the hooks it changes
 * and calls the base's through {@link #base}.
 * <p>
 * The wrapper is a {@link SkillInteraction} of the same skill and trigger, so the use event, the gates, the costs and
 * the level are the same as for the base. Start, sustain and run conditions are the base's followed by any the
 * subclass adds.
 * <p>
 * A skill-specific override rewrites the skill outright: it extends {@link SkillInteraction} directly.
 *
 * @param <S> the skill
 */
public abstract class WrappingSkillInteraction<S extends Skill> extends SkillInteraction<S> {

    /** The behaviour being wrapped, the skill's own. */
    @Getter
    private final SkillInteraction<S> base;

    /** The conditions this wrapper adds after the base's. */
    private final List<InteractionCondition> extraStart = new ArrayList<>();
    private final List<InteractionCondition> extraSustain = new ArrayList<>();
    private final List<InteractionCondition> extraRun = new ArrayList<>();

    protected WrappingSkillInteraction(@NotNull SkillInteraction<S> base) {
        super(base.getSkill(), base.getTrigger(), base.getLevels(), base.getCosts());
        this.base = base;
    }

    @Override
    protected void addStartCondition(@NotNull InteractionCondition condition) {
        if (base == null) {
            // SkillInteraction's own, added while constructing: the base has the same ones
            return;
        }
        extraStart.add(condition);
    }

    @Override
    protected void addSustainCondition(@NotNull InteractionCondition condition) {
        if (base == null) {
            return;
        }
        extraSustain.add(condition);
    }

    @Override
    protected void addCondition(@NotNull InteractionCondition condition) {
        if (base == null) {
            return;
        }
        extraRun.add(condition);
    }

    @Override
    public @NotNull List<InteractionCondition> getStartConditions() {
        return concat(base.getStartConditions(), extraStart);
    }

    @Override
    public @NotNull List<InteractionCondition> getSustainConditions() {
        return concat(base.getSustainConditions(), extraSustain);
    }

    @Override
    public @NotNull List<InteractionCondition> getConditions() {
        return concat(base.getConditions(), extraRun);
    }

    @Override
    public @NotNull List<SkillInteraction<S>> getBackground() {
        return base.getBackground();
    }

    @Override
    protected boolean firesUseEvent() {
        return base.firesUseEvent();
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return base.beforeCosts(player, level, context);
    }

    @Override
    protected @NotNull SkillCosts.Outcome payCosts(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
        return base.payCosts(player, level, context);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return base.start(player, level, context);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return base.tick(player, level, context);
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        base.end(player, level, context, result);
    }

    @Override
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull InteractionContext context) {
        return base.blockingItem(player, context);
    }

    @Override
    public @Nullable ItemStack idleBlockingItem(@NotNull Player player) {
        return base.idleBlockingItem(player);
    }

    private static @NotNull List<InteractionCondition> concat(@NotNull List<InteractionCondition> first,
                                                              @NotNull List<InteractionCondition> second) {
        if (second.isEmpty()) {
            return first;
        }
        final List<InteractionCondition> all = new ArrayList<>(first.size() + second.size());
        all.addAll(first);
        all.addAll(second);
        return List.copyOf(all);
    }
}
