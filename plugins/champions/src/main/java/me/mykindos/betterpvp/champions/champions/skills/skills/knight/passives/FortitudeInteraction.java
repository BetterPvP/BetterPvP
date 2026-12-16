package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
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
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Fortitude: after a hit, the knight heals back the damage taken, up to a cap, a little every interval. The hit is
 * recorded on damage taken at {@code HIGHEST}, where its listener ran; the healing loop ran every 250 ms and is now a
 * background interaction on the tick input that acts every fifth tick. What is left to heal is kept through death,
 * as the listener's map kept it.
 */
@Singleton
public class FortitudeInteraction extends SkillInteraction<Fortitude> {

    /** What is left to heal back, and when it last healed. */
    static final ActorKey<Healing> HEALING = ActorKey.keptOnDeath("fortitude:healing");

    /** Health still to heal back, and when the last step was. */
    static final class Healing {
        double health;
        long last;

        Healing(double health, long last) {
            this.health = health;
            this.last = last;
        }
    }

    private final ActorStateStore state;
    private final EffectManager effects;
    private final ClientManager clients;
    private final List<SkillInteraction<Fortitude>> background;

    @Inject
    FortitudeInteraction(Fortitude skill, SkillLevelService levels, SkillCosts costs, ActorStateStore state,
                         EffectManager effects, ClientManager clients) {
        super(skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, levels, costs);
        this.state = state;
        this.effects = effects;
        this.clients = clients;
        this.background = List.of(healer(target -> 1.0));
    }

    @Override
    public @NotNull List<SkillInteraction<Fortitude>> getBackground() {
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
        state.set(player.getUniqueId(), HEALING,
                new Healing(Math.min(skill.getMaxHeal(level), event.getDamage()), System.currentTimeMillis()));
    }

    void heal(Player player, int level) {
        heal(player, level, 1.0);
    }

    /**
     * One healing step, if the interval has passed.
     *
     * @param multiplier how many times the normal step this one heals (Iron Will doubles it at low health); what is
     *                   left to heal back goes down by what the step heals
     */
    void heal(Player player, int level, double multiplier) {
        final Healing healing = state.get(player.getUniqueId(), HEALING).orElse(null);
        if (healing == null) {
            return;
        }

        if (UtilTime.elapsed(healing.last, (long) (skill.getHealInterval(level) * 1000))) {
            // The last step heals only what is left, so the total matches the hit
            final double step = Math.min(skill.getHealRate(level) * multiplier, healing.health);
            healing.health -= step;
            healing.last = System.currentTimeMillis();

            boolean hasAntiHeal = effects.hasEffect(player, EffectTypes.ANTI_HEAL);
            if (healing.health <= 0 || hasAntiHeal) {
                state.remove(player.getUniqueId(), HEALING);
            }

            if (!hasAntiHeal) {
                player.getWorld().spawnParticle(Particle.HEART, player.getLocation().add(0, 2, 0), 1, 0.2, 0.2, 0.2, 0);
                double actualHeal = UtilEntity.health(player, step);
                clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_FORTITUDE, actualHeal);
            }
        }
    }

    /**
     * @param multiplier how many times the normal step each step heals, for the player healing
     * @return the background interaction that heals a step each interval until the hit is healed back
     */
    SkillInteraction<Fortitude> healer(ToDoubleFunction<Player> multiplier) {
        return new Heal(multiplier);
    }

    /** Heals a step each interval until the hit is healed back. */
    private final class Heal extends SkillInteraction<Fortitude> {

        private final ToDoubleFunction<Player> multiplier;

        private Heal(ToDoubleFunction<Player> multiplier) {
            super(FortitudeInteraction.this.skill, InteractionInputs.TICK, FortitudeInteraction.this.levels,
                    FortitudeInteraction.this.costs);
            this.multiplier = multiplier;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 5 == 0) { // the listener's loop ran every 250 ms
                heal(player, level, multiplier.applyAsDouble(player));
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
