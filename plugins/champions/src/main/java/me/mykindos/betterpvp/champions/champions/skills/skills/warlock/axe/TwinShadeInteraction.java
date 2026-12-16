package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Twin Shade (CLANS-304), the skill-specific override of Clone: Clone holds {@code charges} uses, each paid with a
 * {@link SkillCharges} charge, one coming back each cooldown, and up to that many clones can be out at once. Each clone
 * is Clone's own (health cost, leap, hunt, blind and slow, heal on hit) and goes when its own lifetime is up.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Clone is Clone.
 */
public class TwinShadeInteraction extends ChargesInteraction<Clone> {

    private final CloneInteraction clone;
    /** How many of the warlock's clones may be out at once. */
    @Getter
    private final int maxClones;

    @AssistedInject
    public TwinShadeInteraction(@Assisted @NotNull CloneInteraction clone, @NotNull SkillCharges charges,
                                @Assisted int maxClones) {
        super(clone, charges);
        this.clone = clone;
        this.maxClones = maxClones;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull TwinShadeInteraction create(@NotNull CloneInteraction clone, int maxClones);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return clone.spawn(player, level, maxClones);
    }
}
