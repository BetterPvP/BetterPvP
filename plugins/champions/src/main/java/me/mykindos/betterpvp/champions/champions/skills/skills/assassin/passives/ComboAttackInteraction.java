package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data.ComboAttackData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Combo Attack: each melee hit deals the combo so far as bonus damage and builds the combo up, to a cap. The combo
 * ends when no hit lands for a while.
 * <p>
 * The listener kept the combo in a map, built it in a damage handler at {@code HIGH} and ended it in an updater every
 * tick. Here the combo is in the actor scope (dropped on quit and death), built on damage dealt at {@code HIGH}, and
 * ended by a background interaction on the tick input. The increment, the cap and the window go through the stat
 * lookup (damage, damage and duration).
 */
@Singleton
public class ComboAttackInteraction extends SkillInteraction<ComboAttack> {

    /** The combo built up so far, and when it was last added to. */
    static final ActorKey<ComboAttackData> COMBO = ActorKey.of("combo-attack:combo");

    private final ActorStateStore state;
    private final List<SkillInteraction<ComboAttack>> background;

    @Inject
    ComboAttackInteraction(ComboAttack skill, SkillLevelService levels, SkillCosts costs, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH, levels, costs);
        this.state = state;
        this.background = List.of(new Expiry());
    }

    @Override
    public @NotNull List<SkillInteraction<ComboAttack>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player damager, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(damager, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** Deals the combo so far on a melee hit and builds it up. */
    void hit(Player damager, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;

        final ComboAttackData combo = state.get(damager.getUniqueId(), COMBO).orElseGet(() -> {
            final ComboAttackData created = new ComboAttackData(0, System.currentTimeMillis());
            state.set(damager.getUniqueId(), COMBO, created);
            return created;
        });

        final double cur = combo.getDamageIncrement();
        event.addModifier(new SkillDamageModifier.Flat(skill, cur));

        final double increment = skill.stat(damager, SkillStat.DAMAGE, skill.getDamageIncrement(level));
        final double max = skill.stat(damager, SkillStat.DAMAGE, skill.getMaxDamageIncrement(level));
        combo.setDamageIncrement(Math.min(cur + increment, max));
        combo.setLast(System.currentTimeMillis());

        damager.getWorld().playSound(damager.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, (float) (0.7f + (0.3f * combo.getDamageIncrement())));
    }

    /** Ends a combo no hit has added to within the window, telling the player how far it got. */
    void expire(Player player, int level) {
        final ComboAttackData combo = state.get(player.getUniqueId(), COMBO).orElse(null);
        if (combo == null) return;
        if (UtilTime.elapsed(combo.getLast(), (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000))) {
            state.remove(player.getUniqueId(), COMBO);
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.combo-attack.ended", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN), Component.text(String.format("%.1f", combo.getDamageIncrement()), NamedTextColor.GREEN));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 5.0f);
        }
    }

    /** Ends the combo once its window runs out. */
    private final class Expiry extends SkillInteraction<ComboAttack> {

        private Expiry() {
            super(ComboAttackInteraction.this.skill, InteractionInputs.TICK, ComboAttackInteraction.this.levels,
                    ComboAttackInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            expire(player, level);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
