package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.data.StackingHitData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Hunters Thrill: each arrow or trident hit in a row gives the ranger more speed, up to a cap; the streak ends when
 * too long passes between hits.
 * <p>
 * The streak is kept in the actor scope (kept through death, as the listener's map was). Hits are counted on damage
 * dealt at {@code NORMAL}, where the listener ran; the streak ends in a background interaction on the tick input,
 * every 100 ms as the listener's updater did. The speed's duration goes through the stat lookup.
 */
@Singleton
public class HuntersThrillInteraction extends SkillInteraction<HuntersThrill> {

    /** The ranger's streak of hits. */
    static final ActorKey<StackingHitData> STREAK = ActorKey.keptOnDeath("hunters-thrill:streak");

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<HuntersThrill>> background;

    @Inject
    HuntersThrillInteraction(HuntersThrill skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                             ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.effects = effects;
        this.state = state;
        this.background = List.of(new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                (player, level, context) -> {
                    if (Bukkit.getCurrentTick() % 2 == 0) {
                        expire(player, level, System.currentTimeMillis());
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<HuntersThrill>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** An arrow or trident hit adds to the streak, and its speed. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (!(event.getProjectile() instanceof Arrow) && !(event.getProjectile() instanceof Trident)) {
            return;
        }
        final StackingHitData streak = state.get(player.getUniqueId(), STREAK).orElseGet(StackingHitData::new);
        streak.addCharge();
        state.set(player.getUniqueId(), STREAK, streak);
        effects.addEffect(player, EffectTypes.SPEED, Math.min(skill.getMaxConsecutiveHits(), streak.getCharge()),
                (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000));
    }

    /** The streak ends once too long has passed since its last hit. */
    void expire(@NotNull Player player, int level, long now) {
        state.get(player.getUniqueId(), STREAK)
                .filter(streak -> now > streak.getLastHit() + (long) (skill.getMaxTimeBetweenShots(level) * 1000L))
                .ifPresent(streak -> state.remove(player.getUniqueId(), STREAK));
    }
}
