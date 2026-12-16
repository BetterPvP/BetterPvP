package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.UnaryOperator;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * A prepared-arrow skill on interactions (CLANS-218): a left click with the bow readies the skill, and the next arrow
 * the player shoots carries it to the first target it hits. It is the fourth launch style of the shared projectile
 * path, so the projectile augments (Multishot, Pierce, Chain) work on it as on any {@link ProjectileSkillInteraction}.
 * <p>
 * <b>A use is split in two.</b> The click is the use: it fires the use event and checks the cooldown, as
 * {@code PrepareArrowSkill} did, and {@link #fire} <i>readies</i> the next shot instead of launching anything. It
 * remembers the change to the use's {@link ProjectileModifiers}, so an augment that wraps the skill
 * ({@link ProjectileOverride}) changes the shot without knowing the skill prepares it. The shot is a background
 * interaction on {@link InteractionInputs#BOW_SHOOT}: it starts the cooldown, works out the modifiers, and fires the
 * volley through {@link ProjectileVolley}. The arrow the bow loosed is the first of the volley, so without augments
 * the shot is exactly the bow's own arrow, as before; with Multishot the others are spawned beside it.
 * <p>
 * <b>The hit</b> is a background interaction on {@link EarlyDamageInputs#DAMAGE_DEALT_NORMAL}, where
 * {@code PrepareArrowSkill}'s damage handler ran: when one of the shot's arrows hits a living target it applies
 * {@link #hit}. Each arrow carries the skill to {@code 1 + pierces} targets ({@link PreparedArrow}); its damage is
 * scaled by the modifiers; a target hit by another arrow of the same shot takes nothing; and Chain jumps on from each
 * hit, dealing the jump's damage and the skill's effect. Both background interactions run whatever the player holds,
 * and both are the skill's own even while an augment wraps it.
 * <p>
 * A subclass writes what the skill does: {@link #hit}, {@link #trail}, and optionally {@link #prepared} (the sound of
 * readying it), {@link #armed} (once per arrow fired, for a skill that changes its arrow) and {@link #fired} (once per
 * shot). A skill that reacts to its arrow landing (Explosive Arrow, Napalm Arrow and the like) returns true from
 * {@link #reactsToLanding()} and writes {@link #landed}, which runs once per arrow of the shot, on
 * {@link InteractionInputs#PROJECTILE_HIT}, whether it hit a block or an entity.
 *
 * @param <S> the skill
 */
public abstract class PreparedArrowSkillInteraction<S extends Skill & PreparedArrowSkill>
        extends ProjectileSkillInteraction<S, Arrow> {

    /** How fast a fully drawn bow looses an arrow, for an arrow fired without a shot ({@link #launch}). */
    private static final double FULL_DRAW_SPEED = 3.0;

    protected final PreparedArrows arrows;
    private final List<SkillInteraction<S>> background;

    protected PreparedArrowSkillInteraction(@NotNull S skill, @NotNull SkillLevelService levels,
                                            @NotNull SkillCosts costs, @NotNull PreparedArrows arrows) {
        super(skill, InteractionInputs.LEFT_CLICK, levels, costs);
        this.arrows = arrows;
        this.background = reactsToLanding()
                ? List.of(new Shot(), new Hit(), new Landed())
                : List.of(new Shot(), new Hit());
    }

    @Override
    public @NotNull List<SkillInteraction<S>> getBackground() {
        return background;
    }

    /**
     * Readying it again while it is ready is refused, with the message {@code PrepareSkill.canUse} sent.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (arrows.isPrepared(player, skill)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.already-prepared",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return null;
    }

    /**
     * Readies the player's next shot, to be fired with {@code change}. Nothing is launched yet; {@code aim} is unused,
     * because the shot goes where the bow looses it.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        arrows.prepare(player, skill, change);
        prepared(player, level);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Fires one arrow, fully drawn, in {@code direction}, carrying the skill. The shot uses this for every arrow
     * after the bow's own.
     */
    @Override
    public @Nullable Arrow launch(@NotNull Player player, int level, @NotNull Vector direction,
                                  @NotNull ProjectileModifiers modifiers) {
        final Arrow arrow = player.launchProjectile(Arrow.class, direction.clone().multiply(FULL_DRAW_SPEED));
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arm(player, level, arrow, modifiers);
        return arrow;
    }

    /**
     * Fire the shot the player readied: the bow's arrow first, then one more per extra direction of the volley,
     * at the bow arrow's speed, draw strength and critical state.
     *
     * @return the arrows fired, the bow's first
     */
    @NotNull List<Arrow> shoot(@NotNull Player player, int level, @NotNull EntityShootBowEvent event,
                               @NotNull Arrow shot, @NotNull ProjectileModifiers modifiers) {
        final Vector velocity = shot.getVelocity();
        final double speed = velocity.length();
        final boolean[] first = {true};
        return ProjectileVolley.fire((caster, lvl, direction, carried) -> {
            if (first[0]) {
                first[0] = false;
                shot.setVelocity(direction.clone().multiply(speed));
                arm(caster, lvl, shot, carried);
                return shot;
            }
            final Arrow extra = caster.launchProjectile(Arrow.class, direction.clone().multiply(speed));
            extra.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            extra.setCritical(shot.isCritical());
            arrows.getCharges().record(extra, event.getForce());
            arm(caster, lvl, extra, carried);
            return extra;
        }, player, level, speed > 0 ? velocity : player.getLocation().getDirection(), modifiers);
    }

    private void arm(@NotNull Player player, int level, @NotNull Arrow arrow, @NotNull ProjectileModifiers modifiers) {
        if (modifiers.pierces() > 0) {
            arrow.setPierceLevel(Math.min(127, arrow.getPierceLevel() + modifiers.pierces()));
        }
        arrows.getProjectiles().track(player, skill, new PreparedArrow(arrow, modifiers, this::trail));
        armed(player, level, arrow, modifiers);
    }

    /**
     * Runs when the player readies the skill: by default the blaze sound every assassin bow skill made.
     */
    protected void prepared(@NotNull Player player, int level) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
    }

    /**
     * Runs once for each arrow of a shot, after it carries the skill: what {@code processEntityShootBowEvent} did.
     */
    protected void armed(@NotNull Player player, int level, @NotNull Arrow arrow,
                         @NotNull ProjectileModifiers modifiers) {
    }

    /**
     * What the skill does to a target one of its arrows hit, or a Chain jump reached.
     */
    protected abstract void hit(@NotNull Player caster, @NotNull LivingEntity target, int level);

    /**
     * Draws the skill's trail where an arrow of it is, each tick of its flight.
     */
    protected abstract void trail(@NotNull Location location);

    /**
     * @return whether the skill does something where its arrow lands, in {@link #landed}. Asked once, while this is
     * built, so it must not read the subclass's fields.
     */
    protected boolean reactsToLanding() {
        return false;
    }

    /**
     * Runs once for each arrow of a shot, where it first lands: on a block or on an entity, before the hit's damage.
     * Only asked when {@link #reactsToLanding()}.
     *
     * @param arrow the arrow, still in flight
     * @param event the hit, which may still be cancelled
     */
    protected void landed(@NotNull Player caster, int level, @NotNull Arrow arrow, @NotNull ProjectileHitEvent event) {
    }

    /** The readied shot, fired when the player looses an arrow. */
    private final class Shot extends SkillInteraction<S> {

        private Shot() {
            super(PreparedArrowSkillInteraction.this.skill, InteractionInputs.BOW_SHOOT,
                    PreparedArrowSkillInteraction.this.levels, PreparedArrowSkillInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
            if (event == null || event.isCancelled() || !(event.getProjectile() instanceof Arrow shot)) {
                return InteractionResult.Success.ADVANCE;
            }
            final UnaryOperator<ProjectileModifiers> change = arrows.peek(player, skill);
            if (change == null || !costs.startCooldown(player, skill, level)) {
                return InteractionResult.Success.ADVANCE;
            }
            arrows.take(player, skill);
            final ProjectileModifiers modifiers = change.apply(modifiers(player, level));
            return fired(player, level, context, shoot(player, level, event, shot, modifiers));
        }
    }

    /** An arrow of a shot landing on a block or an entity, once per arrow. */
    private final class Landed extends SkillInteraction<S> {

        /** Put on an arrow once it has landed, so a piercing arrow lands once. */
        private static final String LANDED = "bpvp_prepared_arrow_landed";

        private Landed() {
            super(PreparedArrowSkillInteraction.this.skill, InteractionInputs.PROJECTILE_HIT,
                    PreparedArrowSkillInteraction.this.levels, PreparedArrowSkillInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final ProjectileHitEvent event = context.getOrNull(InputMeta.PROJECTILE_HIT_EVENT);
            if (event == null || !(event.getEntity() instanceof Arrow arrow)
                    || arrow.getScoreboardTags().contains(LANDED) || arrows.find(player, skill, arrow) == null) {
                return InteractionResult.Success.ADVANCE;
            }
            arrow.addScoreboardTag(LANDED);
            landed(player, level, arrow, event);
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** An arrow of a shot hitting a living target. */
    private final class Hit extends SkillInteraction<S> {

        private Hit() {
            super(PreparedArrowSkillInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL,
                    PreparedArrowSkillInteraction.this.levels, PreparedArrowSkillInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event == null || event.isCancelled() || !event.isDamageeLiving()
                    || !(event.getProjectile() instanceof Arrow arrow)) {
                return InteractionResult.Success.ADVANCE;
            }
            final PreparedArrow prepared = arrows.find(player, skill, arrow);
            if (prepared == null || prepared.isSpent()) {
                return InteractionResult.Success.ADVANCE;
            }

            final LivingEntity target = event.getLivingDamagee();
            final int hit = prepared.hit(target.getUniqueId());
            if (hit < 0) {
                // Another arrow of the same shot already hit them
                event.setCancelled(true);
                return InteractionResult.Success.ADVANCE;
            }

            final ProjectileModifiers modifiers = prepared.getModifiers();
            final double multiplier = modifiers.hitDamage(modifiers.damage(1), hit);
            if (multiplier != 1) {
                event.addModifier(new SkillDamageModifier.Multiplier(skill, multiplier));
            }
            PreparedArrowSkillInteraction.this.hit(player, target, level);
            event.addReason(skill.getName());

            if (modifiers.chains() > 0) {
                ProjectileChain.jump(player, target, event.getDamage() * multiplier, modifiers, prepared.getHits(),
                        (next, damage) -> {
                            arrows.getDamage().processDamageEvent(new DamageEvent(next, player, null,
                                    new SkillDamageCause(skill).withBukkitCause(PROJECTILE), damage,
                                    skill.getName()));
                            PreparedArrowSkillInteraction.this.hit(player, next, level);
                        });
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
