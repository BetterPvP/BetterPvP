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
import java.util.function.UnaryOperator;

/**
 * A projectile skill on interactions (CLANS-218). Every use goes through the shared launch path: {@link #start} works
 * out the use's {@link ProjectileModifiers}, and {@link ProjectileVolley} calls {@link #launch} once for each
 * direction. The skill writes only how one projectile is fired, and what happens once per use in {@link #fired}.
 * <p>
 * The count is the skill's {@link SkillStat#PROJECTILE_COUNT} stat, so a stat modifier that adds projectiles works on
 * every projectile skill. The rest of the modifiers are {@link ProjectileModifiers#SINGLE}'s; the projectile augments
 * (CLANS-220) change them for one player by wrapping the skill ({@link ProjectileOverride}), which fires through
 * {@link #fire} with a change to the modifiers.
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
        return fire(player, level, context, aim(player), UnaryOperator.identity());
    }

    /**
     * One use of the skill, with its modifiers changed: what {@link #start} does, for a wrapper that changes how the
     * skill fires (Multishot, Pierce, Chain) or fires it again (Echo).
     *
     * @param aim    where the volley goes
     * @param change what to do to this use's modifiers before firing
     * @return the use's result
     */
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        final ProjectileModifiers modifiers = change.apply(modifiers(player, level));
        final List<P> launched = ProjectileVolley.fire(this, player, level, aim, modifiers);
        return fired(player, level, context, launched);
    }

    /**
     * @return whether each projectile already passes through every target it meets, so that pierces add nothing
     */
    public boolean piercesEveryTarget() {
        return false;
    }

    /**
     * @return whether the skill may fire more projectiles than its own, so that Multishot can add some. A skill whose
     * effect is tied to a single projectile, such as one that pulls the caster to where it lands (Roped Arrow), says
     * no: with several, the player couldn't tell which one would take them
     */
    public boolean allowsExtraProjectiles() {
        return true;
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
    public @NotNull Vector aim(@NotNull Player player) {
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
