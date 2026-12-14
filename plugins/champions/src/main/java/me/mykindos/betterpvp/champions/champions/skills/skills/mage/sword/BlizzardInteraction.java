package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileVolley;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Blizzard, a channel on right click with a sword: the click pays the initial energy, then each tick the mage keeps
 * their hand raised with the sword and has the energy, it throws a snowball a little off where they look and pushes
 * them back. A snowball that hits an enemy deals no damage: it pushes them along its path and slows them.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set and the snowballs in a map read by a damage
 * handler. Here the channel is a running execution, ended by {@link ChannelInterrupts} as before, and the snowballs are
 * {@link SkillProjectiles} of the mage, found again by a background interaction on damage dealt, which is how the
 * hit reaches the skill: the damage event's damager is the snowball's shooter.
 * <p>
 * <b>Shared projectile path.</b> Each tick's throw is a {@link ProjectileVolley} with the use's change to its
 * modifiers ({@link #fire} keeps it in the context for the ticks): Multishot throws several snowballs a tick, Pierce
 * sends a snowball on past the enemy it hit, and Chain slows and pushes the next enemies along. The slow's duration
 * goes through the stat lookup.
 */
@Singleton
public class BlizzardInteraction extends ProjectileSkillInteraction<Blizzard, BlizzardInteraction.Flake> {

    /** The use's change to its modifiers, kept from the click for every tick's throw. */
    static final ChainKey<UnaryOperator<ProjectileModifiers>> CHANGE = ChainKey.of("blizzard.change");

    private final EnergyService energy;
    private final EffectManager effects;
    private final SkillProjectiles projectiles;
    private final ChannelInterrupts interrupts;
    private final List<SkillInteraction<Blizzard>> background;

    @Inject
    BlizzardInteraction(Blizzard skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                        EnergyService energy, EffectManager effects, SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.energy = energy;
        this.effects = effects;
        this.projectiles = projectiles;
        this.interrupts = interrupts;
        this.background = List.of(new Hit());
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    /**
     * For an override that keeps the channel and changes what a snowball does to the enemy it catches
     * ({@link WhiteoutInteraction}).
     */
    protected BlizzardInteraction(@NotNull BlizzardInteraction base) {
        this(base.skill, base.levels, base.costs, base.interrupts, base.energy, base.effects, base.projectiles);
    }

    @Override
    public @NotNull List<SkillInteraction<Blizzard>> getBackground() {
        return background;
    }

    /**
     * Pays the initial energy and starts the channel; the snowballs are thrown each tick with {@code change}.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        if (!energy.use(player, skill.getName(), skill.getInitialEnergyCost(), true)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        context.set(CHANGE, change);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!player.isHandRaised()
                || !energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)
                || !skill.isHolding(player)) {
            return InteractionResult.Success.ADVANCE;
        }
        final ProjectileModifiers modifiers = context.getOrDefault(CHANGE, UnaryOperator.<ProjectileModifiers>identity())
                .apply(modifiers(player, level));
        ProjectileVolley.fire(this, player, level, aim(player), modifiers);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_SNOW_STEP, 1f, 0.4f);
        pushBack(player, level);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    /**
     * Where this tick's snowball goes: where the mage looks, moved at random across and up their view by the spread.
     */
    @Override
    public @NotNull Vector aim(@NotNull Player player) {
        final int level = levels.getEffectiveLevel(player, skill);
        final Vector forward = player.getLocation().getDirection();
        final Vector worldUp = new Vector(0, 1, 0);
        // When looking nearly straight up or down, fall back to world X as reference
        final Vector screenRight = Math.abs(forward.dot(worldUp)) > 0.99
                ? forward.clone().crossProduct(new Vector(1, 0, 0)).normalize()
                : forward.clone().crossProduct(worldUp).normalize();
        final Vector screenUp = screenRight.clone().crossProduct(forward).normalize();
        return forward.clone()
                .add(screenRight.multiply(UtilMath.randDouble(-skill.getHorizontalSpread(level), skill.getHorizontalSpread(level))))
                .add(screenUp.multiply(UtilMath.randDouble(-skill.getVerticalSpread(level), skill.getVerticalSpread(level))));
    }

    @Override
    public @Nullable Flake launch(@NotNull Player player, int level, @NotNull Vector direction,
                                  @NotNull ProjectileModifiers modifiers) {
        final Snowball snowball = player.launchProjectile(Snowball.class);
        snowball.setVelocity(direction);
        final Flake flake = new Flake(snowball, level, modifiers, modifiers.hitSet(), 0);
        projectiles.track(player, skill, flake);
        return flake;
    }

    private void pushBack(Player player, int level) {
        final Vector vector = player.getLocation().getDirection().multiply(-1).multiply(new Vector(
                skill.getPushbackHorizontalStrength(level),
                skill.getPushbackVerticalStrength(level),
                skill.getPushbackHorizontalStrength(level)));
        final VelocityData data = new VelocityData(vector,
                skill.getPushbackHorizontalStrength(level),
                false,
                skill.getPushUpwardStrength(level),
                0,
                skill.getPushbackVerticalStrength(level),
                true);
        UtilVelocity.velocity(player, player, data);
    }

    /**
     * One of the mage's snowballs hit {@code damagee}: push and slow them instead of the hit, then pierce and chain.
     */
    void hit(@NotNull Player player, @NotNull Flake flake, @NotNull LivingEntity damagee, @NotNull DamageEvent event) {
        event.cancel("Snowball");
        final Vector direction = flake.snowball.getVelocity().normalize();
        flake.snowball.remove();
        if (!flake.hits.add(damagee.getUniqueId())) {
            return; // another snowball of this throw already caught them
        }
        freeze(player, damagee, flake.level, direction);
        if (flake.modifiers.chains() > 0) {
            ProjectileChain.jump(player, damagee, 0, flake.modifiers, flake.hits,
                    (next, ignored) -> freeze(player, next, flake.level, direction));
        }
        if (flake.caught < flake.modifiers.pierces()) {
            // Pierce: the snowball goes on from the far side of the enemy it hit
            final Location beyond = damagee.getLocation().add(0, damagee.getHeight() / 2, 0)
                    .add(direction.clone().multiply(damagee.getWidth() + 0.5));
            final Snowball next = player.getWorld().spawn(beyond, Snowball.class, ball -> ball.setShooter(player));
            next.setVelocity(direction.multiply(flake.speed));
            projectiles.track(player, skill, new Flake(next, flake.level, flake.modifiers, flake.hits, flake.caught + 1));
        }
    }

    /** A snowball caught {@code damagee}: push them along its path and slow them. */
    protected void freeze(@NotNull Player player, @NotNull LivingEntity damagee, int level, @NotNull Vector direction) {
        final VelocityData data = new VelocityData(direction,
                skill.getPushForwardStrength(level),
                true,
                0,
                skill.getPushUpwardStrength(level),
                1.0,
                false);
        UtilVelocity.velocity(damagee, player, data);
        effects.addEffect(damagee, player, EffectTypes.SLOWNESS, skill.getSlowStrength(),
                (long) (skill.stat(player, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000));
    }

    /**
     * One snowball in flight, with the level and modifiers it was thrown with and the enemies its throw has caught.
     */
    public static final class Flake implements SkillProjectile {

        private final Snowball snowball;
        private final int level;
        private final ProjectileModifiers modifiers;
        private final Set<UUID> hits;
        private final int caught;
        private final double speed;

        private Flake(Snowball snowball, int level, ProjectileModifiers modifiers, Set<UUID> hits, int caught) {
            this.snowball = snowball;
            this.level = level;
            this.modifiers = modifiers;
            this.hits = hits;
            this.caught = caught;
            this.speed = snowball.getVelocity().length();
        }

        /** @return the snowball this flake is */
        public @NotNull Snowball getSnowball() {
            return snowball;
        }

        @Override
        public void tick() {
            // Vanilla moves the snowball
        }

        @Override
        public boolean isFinished() {
            return !snowball.isValid();
        }

        @Override
        public void finish() {
            snowball.remove();
        }

        @Override
        public void discard() {
            snowball.remove();
        }
    }

    /** The mage's snowball hit someone: the damage event names the mage as its damager. */
    private final class Hit extends SkillInteraction<Blizzard> {

        private Hit() {
            super(BlizzardInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL,
                    BlizzardInteraction.this.levels, BlizzardInteraction.this.costs);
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
                    || !(event.getProjectile() instanceof Snowball snowball)) {
                return InteractionResult.Success.ADVANCE;
            }
            for (Flake flake : projectiles.<Flake>of(player, skill)) {
                if (flake.snowball == snowball) {
                    hit(player, flake, event.getLivingDamagee(), event);
                    break;
                }
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
