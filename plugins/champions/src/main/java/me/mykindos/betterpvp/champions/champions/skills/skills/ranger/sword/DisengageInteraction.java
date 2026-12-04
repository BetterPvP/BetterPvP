package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Disengage, a channel on right click with a sword: a melee hit taken within the window while the sword is held up
 * does no damage, throws the ranger back along the attacker's look with no fall damage, and slows the attacker.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set and the time the sword went up in a map,
 * checked by an updater, and disengaged in a damage handler at {@code HIGHEST}. Here the channel is a running
 * execution with its start in the context, ended by lowering the sword or the window running out (both "failed", as
 * before) or by {@link ChannelInterrupts}; the disengage is a background interaction on damage taken at
 * {@code HIGHEST} that ends the channel. The slow's duration goes through the stat lookup.
 */
@Singleton
public class DisengageInteraction extends SkillInteraction<Disengage> {

    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    /** When the channel started. */
    static final ChainKey<Long> STARTED_AT = ChainKey.ofLong("disengage.started_at");

    /** Set on the channel once a hit was disengaged, which ends it. */
    static final ChainKey<Boolean> DISENGAGED = ChainKey.ofBoolean("disengage.disengaged");

    private final ClientManager clients;
    private final RunningSkills running;
    private final EffectManager effects;
    private final List<SkillInteraction<Disengage>> background;

    @Inject
    DisengageInteraction(Disengage skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                         ClientManager clients, RunningSkills running, EffectManager effects) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.running = running;
        this.effects = effects;
        this.background = List.of(new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, levels, costs,
                (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    final InteractionContext channel = running.context(player, skill).orElse(null);
                    if (event != null && channel != null) {
                        disengage(player, channel, event);
                    }
                }));
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    public @NotNull List<SkillInteraction<Disengage>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(STARTED_AT, System.currentTimeMillis());
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (context.has(DISENGAGED)) {
            return InteractionResult.Success.ADVANCE;
        }
        if (!clients.search().online(player).getGamer().isHoldingRightClick() || !inWindow(context, level)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.failed",
                    skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            return InteractionResult.Success.ADVANCE;
        }
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    private boolean inWindow(@NotNull InteractionContext channel, int level) {
        return !UtilTime.elapsed(channel.getOrDefault(STARTED_AT, 0L), (long) skill.getChannelDuration(level) * 1000L);
    }

    /** A melee hit taken in the window: no damage, the ranger is thrown clear, and the attacker slowed. */
    void disengage(@NotNull Player player, @NotNull InteractionContext channel, @NotNull DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE) || channel.has(DISENGAGED)
                || event.getDamager() == null) {
            return;
        }
        final int level = channel.getOrDefault(LEVEL, 1);
        if (!inWindow(channel, level)) {
            return;
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 2.0f, 2.0f);
        final LivingEntity attacker = event.getDamager();
        final Vector direction = attacker.getLocation().getDirection();

        event.setKnockback(false);
        event.addModifier(new SkillDamageModifier.Multiplier(skill, 0));
        UtilVelocity.velocity(player, attacker, new VelocityData(direction, 2.2, true, 0, 0.4, 1.5, true));

        effects.addEffect(player, EffectTypes.NO_FALL, 3000);
        effects.addEffect(attacker, player, EffectTypes.SLOWNESS, skill.getSlowStrength(),
                (long) (skill.stat(player, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000));
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.disengage.success");
        channel.set(DISENGAGED, true);
    }
}
