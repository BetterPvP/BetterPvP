package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Illusion, a channel on right click with a sword: the caster vanishes and a decoy runs off where they look, for as
 * long as they hold right click. When it ends, the decoy bursts, slowing enemies near it, and only then does the
 * cooldown start.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set and their decoys in a map, both run by an
 * updater every tick, and ended a channel on silence, stun, levitation, water, death and quit with
 * {@code ChannelSkill}'s listeners. Here the channel is a running execution with the decoy in its context, with
 * {@link ChannelInterrupts} as its sustain conditions, and the burst is {@link #end}, which runs however the channel
 * ended. Its refusal while on cooldown (Illusion is not a {@code CooldownSkill}, so nothing else checks) is
 * {@link #beforeCosts}. The vanish, the slowness and its radius go through the stat lookup (duration, duration and
 * radius), and so does the cooldown.
 * <p>
 * <b>Why this is still a listener.</b> The decoy being killed ends the illusion, and the death of an entity that is
 * not the caster is not an input core has, so that handler stays.
 */
@Singleton
public class IllusionInteraction extends SkillInteraction<Illusion> implements Listener {

    /** The channel lasts until the caster lets go, the decoy dies or runs out, or an interrupt ends it. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    /** The decoy of this channel, until it bursts. */
    static final ChainKey<IllusionDecoy> DECOY = ChainKey.of("illusion.decoy");

    private final RunningSkills running;
    private final EffectManager effects;
    private final CooldownManager cooldowns;
    private final ClientManager clients;
    private final EntityHealthService healthService;

    @Inject
    IllusionInteraction(Illusion skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                        RunningSkills running, EffectManager effects, CooldownManager cooldowns,
                        ClientManager clients, EntityHealthService healthService) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.running = running;
        this.effects = effects;
        this.cooldowns = cooldowns;
        this.clients = clients;
        this.healthService = healthService;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (!cooldowns.hasCooldown(player, skill.getName())) {
            return null;
        }

        UtilMessage.message(player, "core.prefix.cooldown", "champions.skill.cooldown",
                skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)),
                Component.text(String.valueOf(Math.max(0, cooldowns.getAbilityRecharge(player, skill.getName()).getRemaining())), NamedTextColor.GREEN));
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);
        context.set(DECOY, new IllusionDecoy(player, level, skill.getHealth(), healthService, duration));

        // Named after this skill so ending an illusion never lifts a Smoke Bomb the caster is also under.
        effects.addEffect(player, EffectTypes.VANISH, skill.getName(), 1, duration);

        new SoundEffect(Sound.BLOCK_COMPARATOR_CLICK, 1.4f, 1.0f).play(player);
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final IllusionDecoy decoy = context.getOrNull(DECOY);
        if (decoy == null || decoy.isExpired() || !skill.isHolding(player)
                || !clients.search().online(player).getGamer().isHoldingRightClick()) {
            return InteractionResult.Success.ADVANCE;
        }

        decoy.tick(player.getLocation().getYaw(), skill.getTurnRate(), skill.getSpeed());
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        burst(player, context);
    }

    /**
     * Despawns the illusion, punishes whoever was standing next to it, and only then starts the cooldown.
     * <p>
     * Idempotent, because a channel can end from {@link #end} or from the decoy dying, and the second finds no decoy.
     */
    void burst(Player player, InteractionContext context) {
        final IllusionDecoy decoy = context.remove(DECOY).orElse(null);
        if (decoy == null) {
            return;
        }

        final Location location = decoy.getLocation();
        decoy.remove();
        effects.removeEffect(player, EffectTypes.VANISH, skill.getName());

        Particle.LARGE_SMOKE.builder()
                .location(location.clone().add(0, 1, 0))
                .receivers(60)
                .count(40)
                .offset(0.4, 0.7, 0.4)
                .speed(0.02)
                .spawn();
        Particle.CAMPFIRE_COSY_SMOKE.builder()
                .location(location.clone().add(0, 1, 0))
                .receivers(60)
                .count(12)
                .offset(0.5, 0.5, 0.5)
                .speed(0.01)
                .spawn();
        new SoundEffect(Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2f, 1.0f).play(location);
        new SoundEffect(Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.6f, 1.0f).play(player.getLocation());

        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getSlownessRadius());
        final long slowness = (long) (skill.stat(player, SkillStat.DURATION, skill.getSlownessDuration()) * 1000L);
        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, location, radius)) {
            effects.addEffect(target, player, EffectTypes.SLOWNESS, skill.getName(),
                    skill.getSlownessStrength(), slowness, true);
        }

        // Illusion is not a CooldownSkill, so its cooldown is read through the stat lookup here
        final double cooldown = skill.stat(player, SkillStat.COOLDOWN, skill.getCooldown(decoy.getLevel()));
        cooldowns.use(player, skill.getName(), cooldown, true, true, false, skill.isHolding(player));
    }

    /** The caster holds an invisible shield while channelling, and while Illusion is ready, as before. */
    @Override
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull InteractionContext context) {
        return idleBlockingItem(player);
    }

    @Override
    public @Nullable ItemStack idleBlockingItem(@NotNull Player player) {
        return cooldowns.hasCooldown(player, skill.getName()) ? null : RightClickEvent.INVISIBLE_BLOCKING_ITEM;
    }

    /**
     * Cutting the illusion down ends it exactly as letting go would - smoke, slowness and all. Whoever swung is
     * standing next to it when it bursts, so calling the bluff still costs them the slow. (See the class comment for
     * why this is a listener.)
     */
    @EventHandler
    public void onDecoyDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Mannequin body)) return;
        for (Player owner : Bukkit.getOnlinePlayers()) {
            final InteractionContext channel = running.context(owner, skill).orElse(null);
            final IllusionDecoy decoy = channel == null ? null : channel.getOrNull(DECOY);
            if (decoy != null && decoy.isBody(body)) {
                burst(owner, channel);
                return;
            }
        }
    }
}
