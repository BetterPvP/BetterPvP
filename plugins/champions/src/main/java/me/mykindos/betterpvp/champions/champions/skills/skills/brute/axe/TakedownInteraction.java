package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.scheduler.BPVPTask;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Takedown, on right click with an axe while airborne: the brute lunges forward, and the first enemy they run into
 * takes the hit; both are slowed and kept on the ground for a while, and the brute takes the recoil. The lunge ends
 * without a hit once the brute has been back on the ground for three quarters of a second.
 * <p>
 * The listener skill refused a use from the ground in {@code canUse}, with a message; that is {@link #beforeCosts}
 * here. Its lunging players were a map ticked by an updater; here the lunge is kept in the actor scope (dropped on
 * death and quit, as the map dropped a dead player) and a background interaction on the tick input looks for the
 * collision. Damage and the slow's duration go through the stat lookup.
 */
@Singleton
public class TakedownInteraction extends SkillInteraction<Takedown> {

    /** When the lunge started, while it lasts. */
    static final ActorKey<Long> LUNGING = ActorKey.of("takedown:lunging");

    private final TaskScheduler taskScheduler;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final DamageEventProcessor damageEventProcessor;
    private final List<SkillInteraction<Takedown>> background;

    @Inject
    TakedownInteraction(Takedown skill, SkillLevelService levels, SkillCosts costs, TaskScheduler taskScheduler,
                        EffectManager effects, ActorStateStore state, DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.taskScheduler = taskScheduler;
        this.effects = effects;
        this.state = state;
        this.damageEventProcessor = damageEventProcessor;
        this.background = List.of(new Collide());
    }

    @Override
    public @NotNull List<SkillInteraction<Takedown>> getBackground() {
        return background;
    }

    /**
     * Takedown can't be used from the ground.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (Footing.isGrounded(player)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.brute.takedown.grounded",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return null;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        VelocityData velocityData = new VelocityData(player.getLocation().getDirection(), velocityStrength(),
                false, 0.0D, 0.4D, 0.6D, false);
        UtilVelocity.velocity(player, null, velocityData, VelocityType.CUSTOM);
        taskScheduler.addTask(new BPVPTask(player.getUniqueId(), uuid -> !Footing.isGrounded(uuid), uuid -> {
            if (Bukkit.getPlayer(uuid) != null) {
                effects.addEffect(player, player, EffectTypes.NO_FALL, skill.getName(), (int) skill.getFallDamageLimit(),
                        250L, true, true, Footing::isGrounded);
            }
        }, 1000));
        state.set(player.getUniqueId(), LUNGING, System.currentTimeMillis());
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * One tick of a lunge: hit the first enemy in the way, or end once the brute has landed.
     */
    void update(Player player, int level) {
        final Long started = state.get(player.getUniqueId(), LUNGING).orElse(null);
        if (started == null) {
            return;
        }
        if (player.isDead()) {
            state.remove(player.getUniqueId(), LUNGING);
            return;
        }

        final Location midpoint = UtilPlayer.getMidpoint(player).clone();
        final Vector velocity = player.getVelocity().normalize().multiply(0.5);
        if (!Double.isFinite(velocity.getX()) || !Double.isFinite(velocity.getY()) || !Double.isFinite(velocity.getZ())) {
            return;
        }

        final Optional<LivingEntity> hit = UtilEntity.interpolateCollision(midpoint,
                        midpoint.clone().add(velocity),
                        (float) 0.9,
                        ent -> UtilEntity.IS_ENEMY.test(player, ent) && ent instanceof LivingEntity living
                                && canHit(player, living))
                .map(RayTraceResult::getHitEntity).map(LivingEntity.class::cast);

        if (hit.isPresent()) {
            if (hit.get().getType() == EntityType.ARMOR_STAND || hit.get().hasMetadata("AlmPet")) {
                return;
            }
            if (collide(player, level, hit.get())) {
                state.remove(player.getUniqueId(), LUNGING);
            }
            return;
        }

        if ((Footing.isGrounded(player) && UtilTime.elapsed(started, 750L))
                || player.getGameMode() == GameMode.SPECTATOR) {
            state.remove(player.getUniqueId(), LUNGING);
        }
    }

    /**
     * @return how hard the lunge throws the brute: the skill's velocity by default
     */
    protected double velocityStrength() {
        return skill.getVelocityStrength();
    }

    /**
     * @return whether the lunge can still run into {@code target}: always, by default, as the first hit ends it
     */
    protected boolean canHit(@NotNull Player player, @NotNull LivingEntity target) {
        return true;
    }

    /**
     * The lunge runs into {@code target}.
     *
     * @return whether the lunge ends: by default it does, on its first hit
     */
    protected boolean collide(@NotNull Player player, int level, @NotNull LivingEntity target) {
        doTakedown(player, level, target);
        return true;
    }

    /** The lunge runs into {@code target}. */
    void doTakedown(Player player, int level, LivingEntity target) {
        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.GREEN), name);
        damageEventProcessor.processDamageEvent(new DamageEvent(target, player, null, new SkillDamageCause(skill),
                skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)), "Takedown"));

        UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                Component.text(player.getName(), NamedTextColor.GREEN), name);
        damageEventProcessor.processDamageEvent(new DamageEvent(player, target, null, new SkillDamageCause(skill),
                skill.getRecoilDamage(level), "Takedown Recoil"));

        long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);
        effects.addEffect(player, EffectTypes.NO_JUMP, duration);
        effects.addEffect(target, player, EffectTypes.NO_JUMP, duration);
        effects.addEffect(player, EffectTypes.SLOWNESS, skill.getSlownessStrength(), duration);
        effects.addEffect(target, player, EffectTypes.SLOWNESS, skill.getSlownessStrength(), duration);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, SoundCategory.PLAYERS, 1.2F, 0.5f);
    }

    /** Looks for the lunge's collision every tick, whatever the brute holds. */
    private final class Collide extends SkillInteraction<Takedown> {

        private Collide() {
            super(TakedownInteraction.this.skill, InteractionInputs.TICK, TakedownInteraction.this.levels,
                    TakedownInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            update(player, level);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
