package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileVolley;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Inferno, a channel on right click with a sword: each tick the mage keeps their hand raised with the sword and has
 * the energy, it throws a flame a little off where they look. A flame that touches an enemy sets them alight and hurts
 * them (or only hisses, in water), after which nobody's flames hurt that enemy for the immune time.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set, ticked them in an updater and kept the
 * immune enemies in its own map. Here the channel is a running execution, ended by {@link ChannelInterrupts} as before,
 * and the immunity is state of the enemy in the {@link ActorStateStore} that lapses after the immune time. Each flame
 * is its own {@link ThrowableListener}, carrying the level and modifiers it was thrown with.
 * <p>
 * <b>Shared projectile path.</b> Each tick's throw is a {@link ProjectileVolley} with the use's change to its
 * modifiers ({@link #fire} keeps it in the context): Multishot throws several flames a tick, Pierce lets a flame burn
 * on through enemies, and Chain sets the next enemies alight. The damage and burn time go through the stat lookup.
 */
@Singleton
public class InfernoInteraction extends ProjectileSkillInteraction<Inferno, ThrowableItem> {

    /** The use's change to its modifiers, kept from the click for every tick's throw. */
    static final ChainKey<UnaryOperator<ProjectileModifiers>> CHANGE = ChainKey.of("inferno.change");

    /** Set on an enemy a flame hurt, for as long as flames can't hurt them again. */
    static final ActorKey<Boolean> IMMUNE = ActorKey.of("inferno:immune");

    private final EnergyService energy;
    private final ThrowableHandler throwables;
    private final DamageEventProcessor damageEventProcessor;
    private final ActorStateStore state;

    @Inject
    InfernoInteraction(Inferno skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                       EnergyService energy, ThrowableHandler throwables, DamageEventProcessor damageEventProcessor,
                       ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.energy = energy;
        this.throwables = throwables;
        this.damageEventProcessor = damageEventProcessor;
        this.state = state;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    /**
     * Starts the channel; the flames are thrown each tick with {@code change}.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        context.set(CHANGE, change);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!skill.isHolding(player) || !player.isHandRaised()
                || !energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)) {
            return InteractionResult.Success.ADVANCE;
        }
        final ProjectileModifiers modifiers = context.getOrDefault(CHANGE, UnaryOperator.<ProjectileModifiers>identity())
                .apply(modifiers(player, level));
        ProjectileVolley.fire(this, player, level, aim(player), modifiers);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GHAST_SHOOT, 0.1F, 1.0F);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    public @Nullable ThrowableItem launch(@NotNull Player player, int level, @NotNull Vector direction,
                                          @NotNull ProjectileModifiers modifiers) {
        final Item fire = player.getWorld().dropItem(player.getEyeLocation(), new ItemStack(Material.BLAZE_POWDER));
        final ThrowableItem throwableItem = new ThrowableItem(new Flame(level, modifiers), fire, player,
                skill.getName(), 5000L);
        throwableItem.setCanHitFriendlies(false);
        throwableItem.setRemoveInWater(true);
        throwableItem.setRemoveOnCollision(modifiers.pierces() == 0);
        throwables.addThrowable(throwableItem);
        fire.teleport(player.getEyeLocation());
        final Vector velocity = direction.clone().add(new Vector(UtilMath.randDouble(-0.1, 0.1),
                UtilMath.randDouble(-0.15, 0.15), UtilMath.randDouble(-0.1, 0.1))).multiply(1.5);
        fire.setVelocity(velocity);
        return throwableItem;
    }

    /** A flame touched {@code hit}. */
    void hit(@NotNull Player thrower, @NotNull ThrowableItem throwableItem, @NotNull Flame flame,
             @NotNull LivingEntity hit) {
        if (hit instanceof ArmorStand || throwableItem.getImmunes().contains(hit)) {
            return;
        }
        if (state.get(hit.getUniqueId(), IMMUNE).isPresent()) {
            return;
        }
        throwableItem.getImmunes().add(hit);
        if (!flame.hits.add(hit.getUniqueId())) {
            return;
        }
        final double damage = flame.modifiers.hitDamage(flame.modifiers.damage(
                skill.stat(thrower, SkillStat.DAMAGE, skill.getDamage(flame.level))), flame.caught);
        burn(thrower, hit, flame.level, damage);
        if (flame.modifiers.chains() > 0) {
            ProjectileChain.jump(thrower, hit, damage, flame.modifiers, flame.hits,
                    (next, jump) -> {
                        if (state.get(next.getUniqueId(), IMMUNE).isEmpty()) {
                            burn(thrower, next, flame.level, jump);
                        }
                    });
        }
        flame.caught++;
        if (flame.caught > flame.modifiers.pierces()) {
            throwableItem.getItem().remove();
        }
    }

    private void burn(Player thrower, LivingEntity hit, int level, double damage) {
        state.set(hit.getUniqueId(), IMMUNE, true, Duration.ofMillis((long) (skill.getImmuneTime() * 1000L)));
        if (Footing.isInWater(hit)) {
            thrower.playSound(thrower.getLocation(), Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 1.0f, 1.0f);
            return;
        }
        UtilEntity.setFire(hit, thrower, (long) (skill.stat(thrower, SkillStat.DURATION, skill.getFireDuration(level)) * 1000));
        damageEventProcessor.processDamageEvent(new DamageEvent(hit,
                thrower,
                null,
                new SkillDamageCause(skill).withBukkitCause(DamageCause.PROJECTILE).withCategory(DamageCauseCategory.RANGED),
                damage,
                skill.getName()));
    }

    /** One flame in flight, with the level and modifiers it was thrown with. */
    final class Flame implements ThrowableListener {

        private final int level;
        private final ProjectileModifiers modifiers;
        private final Set<UUID> hits;
        private int caught;

        private Flame(int level, ProjectileModifiers modifiers) {
            this.level = level;
            this.modifiers = modifiers;
            this.hits = modifiers.hitSet();
        }

        @Override
        public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
            if (thrower instanceof Player player) {
                InfernoInteraction.this.hit(player, throwableItem, this, hit);
            }
        }
    }
}
