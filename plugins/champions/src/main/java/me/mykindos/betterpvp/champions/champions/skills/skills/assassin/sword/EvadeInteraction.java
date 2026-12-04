package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.location.Facing;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Evade, a channel on right click with a sword: a melee hit taken while the sword is raised is dodged, teleporting the
 * assassin behind the attacker (or away from them while sneaking), and the cooldown is cut to a short one that grows
 * with how long the sword was up. Lowering the sword or holding it past the window fails.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set and their start time in a map, both checked
 * by an updater every tick; it dodged in a damage handler at {@code LOW} and cancelled the assassin's own hits in one
 * at {@code NORMAL}. Here the channel is a running execution with its start time in the context, with
 * {@link ChannelInterrupts} as its sustain conditions, the dodge is a background interaction on damage taken at
 * {@code LOW} that ends the channel once the teleport lands, and the cancelling is one on damage dealt at
 * {@code NORMAL}. The window goes through the stat lookup (duration).
 * <p>
 * <b>Why this is still a listener.</b> Velocity is cancelled while channelling, and a velocity change is not an input
 * core has, so that handler stays, reading the running channel.
 */
@Singleton
public class EvadeInteraction extends SkillInteraction<Evade> implements Listener {

    /** The channel lasts until the assassin evades, lowers the sword, or holds it up past the window. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    /** When the channel started. */
    static final ChainKey<Long> RAISED_AT = ChainKey.ofLong("evade.raised_at");

    /** Set on the channel once a dodge has landed, which ends it. */
    static final ChainKey<Boolean> EVADED = ChainKey.ofBoolean("evade.evaded");

    private final RunningSkills running;
    private final DamageDelayManager damageDelayManager;
    private final CooldownManager cooldowns;
    private final TeleportRules teleportRules;
    private final List<SkillInteraction<Evade>> background;

    @Inject
    EvadeInteraction(Evade skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                     RunningSkills running, DamageDelayManager damageDelayManager, CooldownManager cooldowns,
                     TeleportRules teleportRules) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.running = running;
        this.damageDelayManager = damageDelayManager;
        this.cooldowns = cooldowns;
        this.teleportRules = teleportRules;
        this.background = List.of(
                new Background(EarlyDamageInputs.DAMAGE_TAKEN_LOW, (player, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        evade(player, event);
                    }
                }),
                new Background(EarlyDamageInputs.DAMAGE_DEALT_NORMAL, (player, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null && channelling(player)) {
                        event.cancel("Skill: Evade");
                    }
                }));
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    public @NotNull List<SkillInteraction<Evade>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(RAISED_AT, System.currentTimeMillis());
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (context.has(EVADED)) {
            return InteractionResult.Success.ADVANCE;
        }

        spawnParticles(player);
        if (!player.isHandRaised()) {
            fail(player, level);
            return InteractionResult.Success.ADVANCE;
        }
        if (!skill.isHolding(player) || Footing.isInLiquid(player)) {
            return InteractionResult.Success.ADVANCE;
        }
        final long raisedAt = context.getOrDefault(RAISED_AT, 0L);
        if (UtilTime.elapsed(raisedAt, (long) (skill.stat(player, SkillStat.DURATION, skill.getActiveDuration(level)) * 1000))) {
            fail(player, level);
            return InteractionResult.Success.ADVANCE;
        }
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    private void fail(Player player, int level) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.failed", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 2.0f, 1.0f);
    }

    boolean channelling(Player player) {
        return running.context(player, skill).map(channel -> !channel.has(EVADED)).orElse(false);
    }

    /** Dodges a melee hit taken while channelling. */
    void evade(Player player, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        final InteractionContext channel = running.context(player, skill).orElse(null);
        if (channel == null || channel.has(EVADED)) return;
        if (event.getDamager() == null) return;
        final int level = channel.getOrDefault(LEVEL, 1);
        LivingEntity ent = event.getDamager();

        event.setKnockback(false);
        event.cancel("Skill Evade");
        player.setVelocity(new Vector(0, 0, 0));
        damageDelayManager.addDelay(event.getDamager(), event.getDamagee(), event.getCause(), (long) (skill.getDamageDelay(level) * 1000L));

        Particle.LARGE_SMOKE.builder()
                .offset(0.3, 0.3, 0.3)
                .count(3)
                .location(player.getLocation().add(0, player.getHeight() / 2, 0))
                .receivers(60)
                .speed(0)
                .spawn();

        final Vector direction = ent.getLocation().toVector().subtract(player.getLocation().toVector()).normalize();
        double distance = ent.getLocation().distance(player.getLocation()) + 1.5;
        final boolean isReverse = player.isSneaking();
        if (isReverse) {
            distance = 1.5;
            direction.multiply(new Vector(-1, 1, -1)); // flip horizontal
        }

        Teleports.teleportToward(teleportRules, player, direction, distance, false, success -> {
            if (!Boolean.TRUE.equals(success)) {
                return;
            }
            player.setVelocity(new Vector(0, 0, 0));
            cooldowns.removeCooldown(player, skill.getName(), true);

            long channelTime = System.currentTimeMillis() - channel.getOrDefault(RAISED_AT, System.currentTimeMillis());
            double channelTimeInSeconds = channelTime / 1000.0;
            double newCooldown = skill.getSuccessCooldown(level) + channelTimeInSeconds * skill.getChannelTimeCooldownMultiplier(level);

            if (!isReverse) {
                if (!Facing.isInFront(ent, player.getLocation())) {
                    player.setRotation(ent.getLocation().getYaw(), ent.getLocation().getPitch());
                }
            }

            cooldowns.use(player, skill.getName(), newCooldown, true);

            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));

            if (ent instanceof Player temp) {
                UtilMessage.message(temp, skill.getClassType().getDisplayName(), "champions.skill.assassin.evade.target-used", Component.text(player.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            }

            channel.set(EVADED, true);
        });
    }

    void spawnParticles(Player player) {
        final Location location = UtilPlayer.getMidpoint(player);
        new SoundEffect(Sound.ENTITY_PLAYER_SMALL_FALL, 1.0f, 0.2f).play(location);
        Particle.BLOCK.builder()
                .count(10)
                .location(location)
                .offset(0.3, 0.3, 0.3)
                .data(Material.BEDROCK.createBlockData())
                .receivers(60)
                .spawn();
    }

    /** No velocity while channelling (see the class comment for why this is a listener). */
    @EventHandler
    public void onCustomVelocity(CustomEntityVelocityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (channelling(player) && levels.getEffectiveLevel(player, skill) > 0) {
            event.setCancelled(true);
        }
    }

    /** One of Evade's handlers that runs beside the channel. */
    private final class Background extends SkillInteraction<Evade> {

        private final BiConsumer<Player, InteractionContext> handler;

        private Background(InteractionInput input, BiConsumer<Player, InteractionContext> handler) {
            super(EvadeInteraction.this.skill, input, EvadeInteraction.this.levels, EvadeInteraction.this.costs);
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
