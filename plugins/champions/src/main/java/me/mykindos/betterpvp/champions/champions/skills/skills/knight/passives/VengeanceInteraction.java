package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Vengeance: each hit the knight takes from a player adds damage to their next melee hit, up to a cap. The next hit
 * runs on damage dealt at {@code LOW} and the counting on damage taken at {@code HIGHEST}, where its listeners ran.
 * <p>
 * The listener reset the count with a task some seconds after each hit dealt; here that reset time is kept with the
 * count and applied when the count is next read, which gives the same numbers without a task. The count is dropped on
 * death, as before.
 */
@Singleton
public class VengeanceInteraction extends SkillInteraction<Vengeance> {

    /** Hits taken since the count last reset. */
    static final ActorKey<Integer> HITS = ActorKey.of("vengeance:hits");

    /** When the count resets, set by each hit dealt. */
    static final ActorKey<Long> RESET_AT = ActorKey.of("vengeance:reset-at");

    private final ActorStateStore state;
    private final List<SkillInteraction<Vengeance>> background;

    @Inject
    VengeanceInteraction(Vengeance skill, SkillLevelService levels, SkillCosts costs, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_LOW, levels, costs);
        this.state = state;
        this.background = List.of(new Count());
    }

    @Override
    public @NotNull List<SkillInteraction<Vengeance>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            onHit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void onHit(Player player, int level, DamageEvent event) {
        if (event.getBukkitCause() != DamageCause.ENTITY_ATTACK) return;

        int numHitsTaken = hits(player);
        double damageIncrease = Math.min(skill.getMaxDamage(level), numHitsTaken * skill.getDamage(level));

        event.addModifier(new SkillDamageModifier.Flat(skill, damageIncrease));

        state.set(player.getUniqueId(), HITS, 0);
        // The listener's reset task waited a whole number of seconds
        state.set(player.getUniqueId(), RESET_AT, System.currentTimeMillis() + (long) skill.getExpirationTime(level) * 1000L);
    }

    void onDamaged(Player player, DamageEvent event) {
        if (event.getDamager() instanceof Player) {
            state.set(player.getUniqueId(), HITS, hits(player) + 1);
        }
    }

    /** The hits counted, after any reset that is due. */
    int hits(Player player) {
        final Long resetAt = state.get(player.getUniqueId(), RESET_AT).orElse(null);
        if (resetAt != null && System.currentTimeMillis() >= resetAt) {
            state.remove(player.getUniqueId(), RESET_AT);
            state.set(player.getUniqueId(), HITS, 0);
        }
        return state.get(player.getUniqueId(), HITS).orElse(0);
    }

    /** Counts the hits taken from players. */
    private final class Count extends SkillInteraction<Vengeance> {

        private Count() {
            super(VengeanceInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST,
                    VengeanceInteraction.this.levels, VengeanceInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                onDamaged(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
