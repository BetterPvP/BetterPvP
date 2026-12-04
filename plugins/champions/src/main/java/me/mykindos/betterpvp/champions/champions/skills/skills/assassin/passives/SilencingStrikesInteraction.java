package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.SilencingStrikesData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Silencing Strikes: enough melee hits on the same player, each soon enough after the last, silence them.
 * <p>
 * The listener kept every assassin's counts in one list, counted in a damage handler at {@code NORMAL} and dropped
 * counts whose window had run out in an updater every tick. Here each assassin's counts, one per target, are in the
 * actor scope (dropped on quit and death), counted on damage dealt at {@code NORMAL}, and a count whose window ran out
 * is started over when the next hit lands, which is the same as having dropped it. The silence goes through the stat
 * lookup (duration).
 */
@Singleton
public class SilencingStrikesInteraction extends SkillInteraction<SilencingStrikes> {

    /** The assassin's hit counts, by target. */
    static final ActorKey<Map<UUID, SilencingStrikesData>> COUNTS = ActorKey.of("silencing-strikes:counts");

    private final EffectManager effects;
    private final ActorStateStore state;

    @Inject
    SilencingStrikesInteraction(SilencingStrikes skill, SkillLevelService levels, SkillCosts costs,
                                EffectManager effects, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.effects = effects;
        this.state = state;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player damager, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            strike(damager, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** Counts a melee hit on a player, silencing them on the last one needed. */
    void strike(Player damager, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamagee() instanceof Player damagee)) return;

        final Map<UUID, SilencingStrikesData> counts = state.get(damager.getUniqueId(), COUNTS).orElseGet(() -> {
            final Map<UUID, SilencingStrikesData> created = new HashMap<>();
            state.set(damager.getUniqueId(), COUNTS, created);
            return created;
        });
        // A count whose window ran out was dropped by the listener's updater, so it starts over
        counts.values().removeIf(data -> UtilTime.elapsed(data.getLastHit(), (long) (skill.getTimeSpan(level) * 1000L)));

        final SilencingStrikesData data = counts.computeIfAbsent(damagee.getUniqueId(),
                target -> new SilencingStrikesData(damager.getUniqueId(), target));
        data.addCount();
        data.setLastHit(System.currentTimeMillis());
        event.addReason(skill.getName());
        if (data.getCount() == skill.getHitsNeeded(level)) {
            effects.addEffect(damagee, EffectTypes.SILENCE,
                    (long) (skill.stat(damager, SkillStat.DURATION, skill.getDuration(level)) * 1000L));
            counts.remove(damagee.getUniqueId());
        }
    }
}
