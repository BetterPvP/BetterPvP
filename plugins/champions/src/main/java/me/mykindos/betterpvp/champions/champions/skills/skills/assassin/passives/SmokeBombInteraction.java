package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectExpireEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Smoke Bomb, on dropping a weapon: vanish for a few seconds and blind enemies nearby. The assassin reappears when the
 * smoke runs out, when they interact or land a melee hit, or when they take damage that isn't melee, poison, bleed or
 * fire; melee hits on them are cancelled meanwhile.
 * <p>
 * It was a toggle skill, used through {@code PlayerUseToggleSkillEvent}. It now fires the same use event as every
 * active skill on interactions, so its gates, costs and "used" message are unchanged. The listener kept who was smoked
 * in a map; here the cast time is in the actor scope (kept through death, so the death handler below still sees it).
 * Its damage handler ran at {@code NORMAL}; its two sides are background interactions on damage dealt and taken at
 * {@code NORMAL}. Its per-tick expiry and particle loop is a background interaction on the tick input. The vanish, the
 * blindness and the blind radius go through the stat lookup (duration, duration and radius).
 * <p>
 * <b>Why this is still a listener.</b> Core has no input for every interaction a player makes (including stepping on
 * a pressure plate), for picking items up, for an effect running out, or for dying, and Smoke Bomb reacts to each of
 * them. Those four handlers stay, reading the same actor scope.
 */
@Singleton
public class SmokeBombInteraction extends SkillInteraction<SmokeBomb> implements Listener {

    /** When the assassin went into the smoke, while they are in it. */
    static final ActorKey<Long> SMOKED = ActorKey.keptOnDeath("smoke-bomb:cast");

    /** How long after the cast an interaction or a hit doesn't reveal the assassin yet. */
    private static final long DEACTIVATION_DELAY = 100L;

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<SmokeBomb>> background;

    @Inject
    SmokeBombInteraction(SmokeBomb skill, SkillLevelService levels, SkillCosts costs, ToggleDrops drops,
                         EffectManager effects, ActorStateStore state) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.effects = effects;
        this.state = state;
        this.background = List.of(
                new Background(EarlyDamageInputs.DAMAGE_DEALT_NORMAL, (player, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        dealt(player, event);
                    }
                }),
                new Background(EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, (player, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        taken(player, event);
                    }
                }),
                new Background(InteractionInputs.TICK, (player, context) ->
                        tickSmoke(player, context.getOrDefault(LEVEL, 1))));
        addStartCondition(drops.weaponDropped());
    }

    @Override
    public @NotNull List<SkillInteraction<SmokeBomb>> getBackground() {
        return background;
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        effects.addEffect(player, EffectTypes.VANISH, skill.getName(), 1, duration(player, level));
        state.set(player.getUniqueId(), SMOKED, System.currentTimeMillis());

        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getBlindRadius(level));
        final long blindness = (long) (skill.stat(player, SkillStat.DURATION, skill.getBlindDuration(level)) * 1000L);
        for (Player target : UtilPlayer.getNearbyEnemies(player, player.getLocation(), radius)) {
            effects.addEffect(target, player, EffectTypes.BLINDNESS, 1, blindness);
        }

        playActivationEffects(player);
        return InteractionResult.Success.ADVANCE;
    }

    private long duration(Player player, int level) {
        return (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);
    }

    private void playActivationEffects(Player player) {
        // Display particle to those only within 30 blocks
        Particle.EXPLOSION_EMITTER.builder()
                .location(player.getLocation())
                .receivers(30)
                .spawn();

        Particle.SQUID_INK.builder()
                .location(player.getLocation())
                .receivers(30)
                .speed(0)
                .count(10)
                .offset(3, 3, 3)
                .spawn();

        player.playSound(player.getLocation(), Sound.BLOCK_CONDUIT_AMBIENT, 2.0f, 1.0f);
        for (int i = 0; i < 3; i++) {
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_LAVA_EXTINGUISH, 2.0F, 0.5F);
        }
    }

    boolean isSmoked(Player player) {
        return state.get(player.getUniqueId(), SMOKED).isPresent();
    }

    private boolean isInDeactivationDelay(Player player) {
        final Long cast = state.get(player.getUniqueId(), SMOKED).orElse(null);
        return cast != null && !UtilTime.elapsed(cast, DEACTIVATION_DELAY);
    }

    /** Leaves the smoke: the vanish ends and the assassin is told. */
    void reappear(Player player) {
        state.remove(player.getUniqueId(), SMOKED);
        effects.removeEffect(player, EffectTypes.VANISH, skill.getName());
        messageAppear(player);
    }

    private void messageAppear(Player player) {
        Particle.GLOW_SQUID_INK.builder()
                .location(player.getLocation())
                .receivers(30)
                .speed(0)
                .count(10)
                .offset(3, 3, 3)
                .spawn();

        player.playSound(player.getLocation().add(0, 1, 0), Sound.ENTITY_ALLAY_HURT, 0.5F, 0.5F);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.smoke-bomb.reappeared");
    }

    /** An interaction or a death reveals the assassin, once the smoke has settled. */
    private void interact(Player player) {
        if (isInDeactivationDelay(player)) return;
        reappear(player);
    }

    /** A smoked assassin landing a melee hit reappears; too soon after the cast, the hit is cancelled instead. */
    void dealt(Player player, DamageEvent event) {
        if (!isSmoked(player)) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;

        if (isInDeactivationDelay(player)) {
            event.setCancelled(true);
            return;
        }

        reappear(player);
    }

    /** Melee hits on a smoked assassin are cancelled; most other damage reveals them. */
    void taken(Player player, DamageEvent event) {
        if (!isSmoked(player)) return;

        if (event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            // While smoke bombed, cancel melee damage from enemies
            event.setCancelled(true);
        } else if (shouldRevealOnDamage(event)) {
            reappear(player);
        }
    }

    private boolean shouldRevealOnDamage(DamageEvent event) {
        return event.getBukkitCause() != EntityDamageEvent.DamageCause.POISON
                && !event.hasReason("Bleed")
                && event.getBukkitCause() != EntityDamageEvent.DamageCause.FIRE
                && event.getBukkitCause() != EntityDamageEvent.DamageCause.FIRE_TICK;
    }

    /** Ends the smoke once it runs out, and trails smoke meanwhile. */
    void tickSmoke(Player player, int level) {
        final Long cast = state.get(player.getUniqueId(), SMOKED).orElse(null);
        if (cast == null || !player.isValid() || player.isDead()) {
            return;
        }

        if (UtilTime.elapsed(cast, duration(player, level))) {
            reappear(player);
            return;
        }

        if (Math.random() < 0.3) {
            Particle.SMOKE.builder()
                    .location(player.getLocation())
                    .receivers(30)
                    .offset(0, 0.2, 0)
                    .count(5)
                    .speed(0)
                    .spawn();
        }
    }

    /** Any interaction reveals a smoked assassin (see the class comment for why this is a listener). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (isSmoked(player)) {
            interact(player);
        }
    }

    /** A smoked assassin picks nothing up, unless config allows it (see the class comment). */
    @EventHandler
    public void onPickup(PlayerAttemptPickupItemEvent event) {
        if (skill.isAllowPickupItems()) return;
        if (isSmoked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /** Dying reveals a smoked assassin (see the class comment). */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (isSmoked(player)) {
            interact(player);
            // Dying within the delay leaves the smoke quietly, as the listener's loop dropped dead players
            state.remove(player.getUniqueId(), SMOKED);
        }
    }

    /** The vanish running out ends the smoke (see the class comment). */
    @EventHandler
    public void onEffectExpire(EffectExpireEvent event) {
        if (!(event.getTarget() instanceof Player player)) return;
        if (skill.getName().equals(event.getEffect().getName()) && isSmoked(player)) {
            state.remove(player.getUniqueId(), SMOKED);
            messageAppear(player);
        }
    }

    /** One of Smoke Bomb's handlers that runs beside the toggle. */
    private final class Background extends SkillInteraction<SmokeBomb> {

        private final BiConsumer<Player, InteractionContext> handler;

        private Background(InteractionInput input, BiConsumer<Player, InteractionContext> handler) {
            super(SmokeBombInteraction.this.skill, input, SmokeBombInteraction.this.levels,
                    SmokeBombInteraction.this.costs);
            this.handler = handler;
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            handler.accept(player, context);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
