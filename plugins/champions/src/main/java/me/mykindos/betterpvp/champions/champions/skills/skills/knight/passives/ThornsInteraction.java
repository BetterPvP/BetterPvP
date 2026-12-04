package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Thorns: an attacker's melee hit on the knight hurts them back, at most once per internal cooldown. Runs on damage
 * taken at {@code NORMAL}, where its listener ran.
 * <p>
 * The internal cooldown belongs to the attacker, shared by every knight with Thorns, as the listener's map did. It is
 * kept in the attacker's actor scope, so it is dropped when the attacker dies or quits.
 */
@Singleton
public class ThornsInteraction extends SkillInteraction<Thorns> {

    /** When this attacker's hit on a knight with Thorns last started the internal cooldown. */
    static final ActorKey<Long> LAST_HIT = ActorKey.of("thorns:last-hit");

    private final DamageEventProcessor damageEventProcessor;
    private final ActorStateStore state;

    @Inject
    ThornsInteraction(Thorns skill, SkillLevelService levels, SkillCosts costs,
                      DamageEventProcessor damageEventProcessor, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
        this.state = state;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            thorns(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void thorns(Player p, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (event.getDamager() == null) return;

        LivingEntity damager = event.getDamager();
        final Long last = state.get(damager.getUniqueId(), LAST_HIT).orElse(null);
        if (last == null) {
            state.set(damager.getUniqueId(), LAST_HIT, System.currentTimeMillis());
        } else if (UtilTime.elapsed(last, (long) (skill.getInternalCooldown(level) * 1000L))) {
            damageEventProcessor.processDamageEvent(new DamageEvent(damager, p, null,
                    new SkillDamageCause(skill), skill.getDamage(level), skill.getName()));
            state.set(damager.getUniqueId(), LAST_HIT, System.currentTimeMillis());
        }
    }
}
