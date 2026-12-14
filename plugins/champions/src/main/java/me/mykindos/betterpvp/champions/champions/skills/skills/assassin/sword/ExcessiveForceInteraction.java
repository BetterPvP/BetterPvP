package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.CustomKnockbackEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Excessive Force, on right click with a sword: for a few seconds the assassin's melee hits knock back again, at a
 * share of the usual strength. The cooldown paid on use is started over when it runs out, so it counts from the end.
 * <p>
 * The listener kept when it runs out in a map, turned knockback back on in a damage handler at {@code HIGH}, and
 * ended it in an updater every 100 ms. Here the end time is in the actor scope (see {@link ExcessiveForce}), knockback
 * is turned back on by a background interaction on damage dealt at {@code HIGH}, and the end is a background
 * interaction on the tick input that acts every second tick. The duration goes through the stat lookup.
 * <p>
 * <b>Why this is still a listener.</b> The knockback's strength is set on {@link CustomKnockbackEvent}, which is not
 * an input core has, so that handler stays, reading the same actor scope.
 */
@Singleton
public class ExcessiveForceInteraction extends SkillInteraction<ExcessiveForce> implements Listener {

    private final ActorStateStore state;
    private final CooldownManager cooldowns;
    private final List<SkillInteraction<ExcessiveForce>> background;

    @Inject
    ExcessiveForceInteraction(ExcessiveForce skill, SkillLevelService levels, SkillCosts costs,
                              ActorStateStore state, CooldownManager cooldowns) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.state = state;
        this.cooldowns = cooldowns;
        this.background = List.of(new Knockback(), new Expiry());
    }

    @Override
    public @NotNull List<SkillInteraction<ExcessiveForce>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        // current time + duration in milliseconds = time in future when ability expires
        final long expirationTimeInMillis = System.currentTimeMillis()
                + (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);
        state.set(player.getUniqueId(), ExcessiveForce.ACTIVE, expirationTimeInMillis);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1f, 1.7f);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Overrides the default no-knockback behavior of assassin's melee attacks while active.
     * <p>
     * Note: This might also affect other skills that set no-knockback, but currently there are none.
     */
    void setKnockback(Player damager, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (skill.isActive(damager)) {
            event.setKnockback(true);
        }
    }

    /** Scales the knockback of an active assassin's melee hit (see the class comment for why this is a listener). */
    @EventHandler(priority = EventPriority.LOW)
    public void onKnockback(CustomKnockbackEvent event) {
        if (!event.getDamageEvent().getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!skill.isActive(damager)) return;
        final int level = levels.getEffectiveLevel(damager, skill);
        if (level <= 0) return;

        event.setMultiplier(event.getMultiplier() * skill.getKnockbackPercent(level));
    }

    /**
     * Ends an Excessive Force that has run out: the cooldown starts over from now, and the player is told.
     */
    void expire(Player player, int level) {
        final Long until = state.get(player.getUniqueId(), ExcessiveForce.ACTIVE).orElse(null);
        if (until == null || until - System.currentTimeMillis() > 0) return;
        state.remove(player.getUniqueId(), ExcessiveForce.ACTIVE);

        cooldowns.removeCooldown(player, skill.getName(), true);
        cooldowns.use(player,
                skill.getName(),
                skill.getCooldown(player, level),
                skill.showCooldownFinished(),
                true,
                skill.isCancellable(),
                skill::shouldDisplayActionBar);

        // Notify
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ended", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
    }

    /** The active assassin lands a hit. */
    private final class Knockback extends SkillInteraction<ExcessiveForce> {

        private Knockback() {
            super(ExcessiveForceInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH,
                    ExcessiveForceInteraction.this.levels, ExcessiveForceInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                setKnockback(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** Ends it once it runs out. */
    private final class Expiry extends SkillInteraction<ExcessiveForce> {

        private Expiry() {
            super(ExcessiveForceInteraction.this.skill, InteractionInputs.TICK,
                    ExcessiveForceInteraction.this.levels, ExcessiveForceInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 2 == 0) { // the listener's loop ran every 100 ms
                expire(player, level);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
