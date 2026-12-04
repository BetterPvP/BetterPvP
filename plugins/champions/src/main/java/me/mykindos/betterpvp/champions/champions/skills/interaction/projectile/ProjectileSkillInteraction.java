package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A projectile skill on interactions (CLANS-218). Every use goes through the shared launch path: {@link #start} works
 * out the use's {@link ProjectileModifiers}, and {@link ProjectileVolley} calls {@link #launch} once for each
 * direction. The skill writes only how one projectile is fired, and what happens once per use in {@link #fired}.
 * <p>
 * The count is the skill's {@link SkillStat#PROJECTILE_COUNT} stat, so a stat modifier that adds projectiles works on
 * every projectile skill. The rest of the modifiers are {@link ProjectileModifiers#SINGLE}'s until the projectile
 * augments set them (CLANS-220), by overriding {@link #modifiers}.
 *
 * @param <S> the skill
 * @param <P> what one launch produces
 */
public abstract class ProjectileSkillInteraction<S extends Skill, P> extends SkillInteraction<S>
        implements ProjectileSkill<P> {

    protected ProjectileSkillInteraction(@NotNull S skill, @NotNull InteractionInput trigger,
                                         @NotNull SkillLevelService levels, @NotNull SkillCosts costs) {
        super(skill, trigger, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final ProjectileModifiers modifiers = modifiers(player, level);
        final List<P> launched = ProjectileVolley.fire(this, player, level, aim(player), modifiers);
        return fired(player, level, context, launched);
    }

    /**
     * @return how this use fires: by default one projectile per {@link SkillStat#PROJECTILE_COUNT}, from a base of
     * {@link #baseCount}, carrying nothing else
     */
    protected @NotNull ProjectileModifiers modifiers(@NotNull Player player, int level) {
        final int count = (int) skill.stat(player, SkillStat.PROJECTILE_COUNT, baseCount(level));
        return ProjectileModifiers.SINGLE.withCount(Math.max(1, count));
    }

    /**
     * @return how many projectiles one use fires before any modifier
     */
    protected int baseCount(int level) {
        return 1;
    }

    /**
     * @return where the caster aims: where they look, by default
     */
    protected @NotNull Vector aim(@NotNull Player player) {
        return player.getLocation().getDirection();
    }

    /**
     * Runs once per use, after every projectile of it has been fired: sounds, state and the like.
     *
     * @param launched what was fired, centre first
     * @return the use's result
     */
    protected @NotNull InteractionResult fired(@NotNull Player player, int level, @NotNull InteractionContext context,
                                               @NotNull List<P> launched) {
        return InteractionResult.Success.ADVANCE;
    }
}
