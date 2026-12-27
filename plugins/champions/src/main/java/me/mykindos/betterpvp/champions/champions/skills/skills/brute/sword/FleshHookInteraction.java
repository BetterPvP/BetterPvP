package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileVolley;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Flesh Hook, held on right click with a sword: charges while the click is held, and on letting go throws a hook
 * whose speed grows with the charge. The first enemy it catches is pulled back to the brute and damaged by the skill's
 * damage times the charge. The cooldown starts once every hook has landed or run out.
 * <p>
 * The listener skill kept the charge in a map ticked by {@code ChargeSkill}'s updater, the hooks in another map ticked
 * by its own, and lost the charge on the channel interrupts through {@code ChannelSkill}'s listeners. Here one
 * {@code Running} execution holds the charge ({@link #CHARGE}, which the charge bar reads) and then waits for its
 * hooks; an interrupt while charging ends it without a throw, as before. Each hook is its own
 * {@link ThrowableListener}, so the caster, level, charge and modifiers travel with it instead of in a map.
 * <p>
 * <b>Shared projectile path.</b> The throw goes through {@link ProjectileVolley}, one hook per direction of the
 * use's {@link ProjectileModifiers}. Because the throw happens on letting go rather than on the click,
 * {@link #fire} starts the charge and keeps the use's change to the modifiers in the context; {@link #tick} fires the
 * volley with it on release. Multishot, Pierce and Chain ({@code ProjectileOverride} calls {@code fire}) therefore
 * reach every hook: the hooks of one use share their hits, a piercing hook passes through and pulls each target, and
 * a chain jumps on from the first catch.
 * <p>
 * <b>Holding.</b> Paper's hold detector can report right click as let go for a tick or two of a real hold, most often
 * on the first ticks after the click. Read raw, that threw the hook the moment it was clicked. The charge therefore only
 * ends once the detector has said nothing is held for longer than {@link #HOLD_GAP_MS}, counted from the click, the same
 * tolerance as Maelstrom's and Crimson Tide's.
 */
@Singleton
public class FleshHookInteraction extends ProjectileSkillInteraction<FleshHook, FleshHookInteraction.Hook> {

    /** The use's change to its modifiers, kept from the click to the throw. */
    static final ChainKey<UnaryOperator<ProjectileModifiers>> CHANGE = ChainKey.of("flesh_hook.change");

    /** The hooks thrown, once let go. */
    static final ChainKey<List<Hook>> HOOKS = ChainKey.of("flesh_hook.hooks");

    /** How long a hook can fly before it is removed. */
    static final long HOOK_LIFETIME = 10_000L;

    /** When the brute was last seen holding right click, in milliseconds. */
    static final ChainKey<Long> LAST_HELD = ChainKey.ofLong("flesh_hook.last_held");

    /**
     * How long the hold detector may say right click is let go before the hook is thrown, in milliseconds. A held
     * right click repeats every 4 ticks (200 ms), so this covers it with room to spare.
     */
    static final long HOLD_GAP_MS = 300;

    protected final ClientManager clients;
    protected final ThrowableHandler throwables;
    protected final DamageEventProcessor damageEventProcessor;
    protected final EffectManager effects;
    protected final ChannelInterrupts interrupts;
    private final Predicate<Player> holdingRightClick;
    private final LongSupplier clock;

    @Inject
    FleshHookInteraction(FleshHook skill, SkillLevelService levels, SkillCosts costs, ClientManager clients,
                         ThrowableHandler throwables, DamageEventProcessor damageEventProcessor,
                         EffectManager effects, ChannelInterrupts interrupts) {
        this(skill, levels, costs, clients, throwables, damageEventProcessor, effects, interrupts,
                player -> clients.search().online(player).getGamer().isHoldingRightClick(),
                System::currentTimeMillis);
    }

    FleshHookInteraction(FleshHook skill, SkillLevelService levels, SkillCosts costs, ClientManager clients,
                         ThrowableHandler throwables, DamageEventProcessor damageEventProcessor,
                         EffectManager effects, ChannelInterrupts interrupts,
                         @NotNull Predicate<Player> holdingRightClick, @NotNull LongSupplier clock) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.throwables = throwables;
        this.damageEventProcessor = damageEventProcessor;
        this.effects = effects;
        this.interrupts = interrupts;
        this.holdingRightClick = holdingRightClick;
        this.clock = clock;
    }

    /**
     * For an override that throws the hook differently: the same skill, trigger and services as {@code base}.
     */
    protected FleshHookInteraction(@NotNull FleshHookInteraction base) {
        this(base.getSkill(), base.getLevels(), base.getCosts(), base.clients, base.throwables,
                base.damageEventProcessor, base.effects, base.interrupts, base.holdingRightClick, base.clock);
    }

    /**
     * Starts charging. The volley is fired with {@code change} when the brute lets go.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        context.set(CHANGE, change);
        context.set(LAST_HELD, clock.getAsLong());
        context.set(CHARGE, new ChargeData((float) skill.stat(player, SkillStat.CHARGE_RATE,
                skill.getChargePerSecond(level))));
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final List<Hook> hooks = context.getOrNull(HOOKS);
        if (hooks != null) {
            return hooks.stream().anyMatch(Hook::inFlight)
                    ? new InteractionResult.Running(Long.MAX_VALUE) : InteractionResult.Success.ADVANCE;
        }

        final ChargeData charge = context.getOrNull(CHARGE);
        if (charge == null || interrupts.interrupted(player, skill)) {
            return InteractionResult.Success.ADVANCE; // interrupted: no throw, as the listener skill cancelled it
        }

        if (!skill.isHolding(player) || !held(player, context)) {
            context.remove(CHARGE);
            final List<Hook> thrown = release(player, level, charge.getCharge(),
                    context.getOrDefault(CHANGE, UnaryOperator.identity()));
            context.set(HOOKS, thrown);
            return thrown.isEmpty() ? InteractionResult.Success.ADVANCE : new InteractionResult.Running(Long.MAX_VALUE);
        }

        charge.tick();
        charge.tickSound(player);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    /**
     * @return whether the brute still holds right click: the detector says so, or it said so (or they clicked) less
     * than {@link #HOLD_GAP_MS} ago
     */
    boolean held(@NotNull Player player, @NotNull InteractionContext context) {
        final long now = clock.getAsLong();
        if (holdingRightClick.test(player)) {
            context.set(LAST_HELD, now);
            return true;
        }
        return now - context.getOrDefault(LAST_HELD, now) <= HOLD_GAP_MS;
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        context.remove(CHARGE);
    }

    /**
     * Throws the hooks at the charge the brute let go at.
     *
     * @return the hooks thrown, centre first
     */
    List<Hook> release(Player player, int level, float charge, UnaryOperator<ProjectileModifiers> change) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        new SoundEffect(Sound.ENTITY_SPLASH_POTION_THROW, 2F, 0.8F).play(player.getLocation());
        final ProjectileModifiers modifiers = change.apply(modifiers(player, level));
        return ProjectileVolley.fire((caster, lvl, direction, mods) -> throwHook(caster, lvl, direction, mods, charge),
                player, level, aim(player), modifiers);
    }

    /**
     * One hook at no charge. A use throws its hooks on letting go, at the charge reached ({@link #release}).
     */
    @Override
    public @Nullable Hook launch(@NotNull Player player, int level, @NotNull Vector direction,
                                 @NotNull ProjectileModifiers modifiers) {
        return throwHook(player, level, direction, modifiers, 0f);
    }

    /**
     * Throws one hook in {@code direction}, faster the more it was charged.
     */
    @NotNull Hook throwHook(@NotNull Player player, int level, @NotNull Vector direction,
                            @NotNull ProjectileModifiers modifiers, float charge) {
        final Hook hook = new Hook(player, level, charge, modifiers);
        final Item item = player.getWorld().dropItem(player.getEyeLocation(), new ItemStack(Material.TRIPWIRE_HOOK));
        final ThrowableItem throwable = new ThrowableItem(hook, item, player, skill.getName(), HOOK_LIFETIME,
                modifiers.pierces() == 0);
        throwable.setCollideGround(true);
        throwable.setStopAtBlocks(true); // a wall or ceiling it strikes is where it lands, not where it drops to
        throwable.setCanHitFriendlies(true);
        throwable.setCollisionRadius(0.6); // default is 0
        hook.throwable = throwable;
        throwables.addThrowable(throwable);

        VelocityData velocityData = new VelocityData(direction, 1 + charge, false, 0, 0.2, 20, false);
        UtilVelocity.velocity(item, player, velocityData);
        // The flight it is thrown on, so a wall it meets on its very first move is still found
        throwable.setLastVelocity(item.getVelocity());
        return hook;
    }

    /**
     * The hook caught {@code hit}: Flesh Hook pulls it to the brute and damages it.
     *
     * @param damage what this catch deals, the charge, pierce and multishot already applied
     */
    protected void caught(@NotNull Hook hook, @NotNull LivingEntity hit, double damage) {
        final Player player = hook.caster;
        final Vector direction = player.getLocation().toVector().subtract(hit.getLocation().toVector()).normalize();
        final double strength = hook.throwable.getItem().getVelocity().length();
        VelocityData velocityData = new VelocityData(direction, strength, false, 0, 0.6, 1, true, true);
        UtilVelocity.velocity(hit, player, velocityData, VelocityType.CUSTOM);
        damage(hook, hit, damage);
    }

    /**
     * The hook struck a block without catching anyone: {@code location} is where it struck, on whichever face, and
     * the hook is held there. Flesh Hook stays there until it runs out, as it did.
     */
    protected void grounded(@NotNull Hook hook, @NotNull Location location) {
    }

    /** Deals a catch's damage and its messages. */
    protected void damage(@NotNull Hook hook, @NotNull LivingEntity hit, double damage) {
        final Player player = hook.caster;
        damageEventProcessor.processDamageEvent(new DamageEvent(hit, player, null,
                new SkillDamageCause(skill).withBukkitCause(PROJECTILE), damage, skill.getName()));

        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + hook.level, NamedTextColor.GREEN));
        UtilMessage.message(hit, skill.getClassType().getDisplayName(), "champions.skill.brute.flesh-hook.pulled-by",
                Component.text(player.getName(), NamedTextColor.YELLOW), name);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(hit.getName()).color(NamedTextColor.YELLOW), name);
        new SoundEffect(Sound.ENTITY_ARROW_HIT_PLAYER, 2f, 2f).play(player);
    }

    /** A catch, with the skill's gates, the hits shared by the use, pierces and chains. */
    private void hit(@NotNull Hook hook, @NotNull LivingEntity hit) {
        final Player player = hook.caster;
        final PlayerCanUseSkillEvent useEvent = UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill));
        if (useEvent.isCancelled()) {
            return;
        }
        hook.throwable.getImmunes().add(hit);
        if (!hook.hits.add(hit.getUniqueId())) {
            return; // another hook of this use already caught them
        }

        final double base = hook.modifiers.damage(skill.stat(player, SkillStat.DAMAGE, skill.getDamage(hook.level))
                * hook.charge);
        final double damage = hook.modifiers.hitDamage(base, hook.caught);
        caught(hook, hit, damage);
        if (hook.modifiers.chains() > 0) {
            ProjectileChain.jump(player, hit, damage, hook.modifiers, hook.hits,
                    (target, jump) -> caught(hook, target, jump));
        }

        hook.caught++;
        if (hook.caught > hook.modifiers.pierces()) {
            hook.throwable.getItem().remove();
        }
    }

    /**
     * One thrown hook: who threw it and how, and what it has caught. It hears its own hits from the throwable
     * handler.
     */
    public final class Hook implements ThrowableListener {

        @Getter
        private final Player caster;
        @Getter
        private final int level;
        @Getter
        private final float charge;
        @Getter
        private final ProjectileModifiers modifiers;
        private final Set<UUID> hits;
        @Getter
        private ThrowableItem throwable;
        private int caught;

        private Hook(Player caster, int level, float charge, ProjectileModifiers modifiers) {
            this.caster = caster;
            this.level = level;
            this.charge = charge;
            this.modifiers = modifiers;
            this.hits = modifiers.hitSet();
        }

        /** @return whether the hook is still out */
        public boolean inFlight() {
            return throwable != null && throwable.getItem() != null && throwable.getItem().isValid();
        }

        @Override
        public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
            FleshHookInteraction.this.hit(this, hit);
        }

        @Override
        public void onThrowableHitGround(ThrowableItem throwableItem, LivingEntity thrower, Location location) {
            grounded(this, location);
        }

        @Override
        public void onTick(ThrowableItem throwableItem) {
            final Location location = throwableItem.getItem().getLocation();
            Particle.CRIT.builder()
                    .count(3)
                    .speed(0)
                    .offset(0.2, 0.2, 0.2)
                    .location(location)
                    .receivers(60)
                    .spawn();
            new SoundEffect(Sound.ITEM_FLINTANDSTEEL_USE, 1.4F, 0.8F).play(location);
        }
    }
}
