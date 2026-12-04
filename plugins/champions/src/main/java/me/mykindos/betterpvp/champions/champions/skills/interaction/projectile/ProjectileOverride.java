package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.function.UnaryOperator;

/**
 * A projectile skill that fires differently for one player: the skill's own behaviour, with every use's
 * {@link ProjectileModifiers} changed. The generic projectile augments (CLANS-220: Multishot, Pierce, Chain) are this,
 * each with its own change, so they work on every skill on the shared launch path without knowing any of them.
 * Everything else, such as Phantom Blade's recall, is the skill's own.
 *
 * @param <S> the skill
 */
public class ProjectileOverride<S extends Skill> extends WrappingSkillInteraction<S> {

    private final ProjectileSkillInteraction<S, ?> projectile;

    /** What this does to each use's modifiers. */
    @Getter
    private final UnaryOperator<ProjectileModifiers> change;

    public ProjectileOverride(@NotNull ProjectileSkillInteraction<S, ?> base,
                              @NotNull UnaryOperator<ProjectileModifiers> change) {
        super(base);
        this.projectile = base;
        this.change = change;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return projectile.fire(player, level, context, projectile.aim(player), change);
    }
}
