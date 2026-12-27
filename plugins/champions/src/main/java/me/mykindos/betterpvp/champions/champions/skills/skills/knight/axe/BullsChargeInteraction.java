package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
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
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Bulls Charge, on right click with an axe: speed for a few seconds, and the next melee hit slows its target. While
 * charging the knight takes no knockback.
 * <p>
 * The listener kept who was charging in a map, checked by a damage handler at {@code HIGH} and an expiry loop every
 * 100 ms. Here the charge's end time is in the actor scope (kept through death, as the map kept it), the two sides of
 * the damage handler are background interactions on damage dealt and taken at {@code HIGH}, and the expiry check is a
 * background interaction on the tick input that acts every second tick.
 * <p>
 * <b>Why this is still a listener.</b> Velocity that isn't from an ally is cancelled while charging. A velocity change
 * is not an input core has, so that handler stays, reading the same actor scope.
 */
@Singleton
public class BullsChargeInteraction extends SkillInteraction<BullsCharge> implements Listener {

    /** When the charge runs out. */
    static final ActorKey<Long> RUNNING = ActorKey.keptOnDeath("bulls-charge:until");

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<BullsCharge>> background;

    @Inject
    BullsChargeInteraction(BullsCharge skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                           ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.effects = effects;
        this.state = state;
        this.background = List.of(new Hit(), new Struck(), new Expiry());
    }

    @Override
    public @NotNull List<SkillInteraction<BullsCharge>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        effects.addEffect(player, EffectTypes.SPEED, skill.getName(), skill.getSpeedStrength(), (long) (skill.stat(player, SkillStat.DURATION, skill.getSpeedDuration(level)) * 1000L));
        UtilSound.playSound(player.getWorld(), player, Sound.ENTITY_ENDERMAN_SCREAM, 1.5F, 0);
        player.getWorld().playEffect(player.getLocation(), Effect.DESTROY_BLOCK, Material.OBSIDIAN.createBlockData());
        state.set(player.getUniqueId(), RUNNING, System.currentTimeMillis() + (long)(skill.stat(player, SkillStat.DURATION, skill.getSpeedDuration(level)) * 1000));
        return InteractionResult.Success.ADVANCE;
    }

    boolean running(Player player) {
        return state.get(player.getUniqueId(), RUNNING).isPresent();
    }

    /** Knockback is off for a charging knight who is hit. */
    void struck(Player player, DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (running(player)) {
            event.setKnockback(false);
        }
    }

    /** The first melee hit while charging slows its target and ends the charge. */
    void hit(Player damager, DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }

        final LivingEntity damagee = event.getLivingDamagee();

        if (running(damager)) {
            if (expire(damager)) {
                state.remove(damager.getUniqueId(), RUNNING);
                return;
            }
            int level = levels.getEffectiveLevel(damager, skill);
            event.setKnockback(false);

            effects.addEffect(damagee, damager, EffectTypes.SLOWNESS, skill.getSlownessStrength(), (long) (skill.stat(damager, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000L));
            effects.removeEffect(damager, EffectTypes.SPEED, skill.getName());

            damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 1.5F, 0.0F);
            damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1.5F, 0.5F);

            if (event.getDamagee() instanceof Player damaged) {
                UtilMessage.message(damaged, skill.getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(damager.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
            }

            UtilMessage.message(damager, skill.getClassType().getDisplayName(), "champions.skill.hit-target", Translations.keyOrText(event.getDamagee().getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
            state.remove(damager.getUniqueId(), RUNNING);
        }
    }

    /** @return whether the charge has run out, telling the knight so */
    boolean expire(Player player) {
        final Long until = state.get(player.getUniqueId(), RUNNING).orElse(null);
        if (until != null && until - System.currentTimeMillis() <= 0) {
            int level = levels.getEffectiveLevel(player, skill);
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ended", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            return true;
        }

        return false;
    }

    /** No velocity from anyone but an ally while charging (see the class comment for why this is a listener). */
    @EventHandler
    public void onKnockback(CustomEntityVelocityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getSource() != null && UtilEntity.isEntityFriendly(player, event.getSource())) return;
        if (running(player)) {
            event.setCancelled(true);
        }
    }

    /** The charging knight lands a hit. */
    private final class Hit extends SkillInteraction<BullsCharge> {

        private Hit() {
            super(BullsChargeInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH,
                    BullsChargeInteraction.this.levels, BullsChargeInteraction.this.costs);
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
                hit(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** The charging knight is hit. */
    private final class Struck extends SkillInteraction<BullsCharge> {

        private Struck() {
            super(BullsChargeInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGH,
                    BullsChargeInteraction.this.levels, BullsChargeInteraction.this.costs);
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
                struck(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** Ends a charge that ran out without a hit. */
    private final class Expiry extends SkillInteraction<BullsCharge> {

        private Expiry() {
            super(BullsChargeInteraction.this.skill, InteractionInputs.TICK, BullsChargeInteraction.this.levels,
                    BullsChargeInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 2 == 0 && expire(player)) { // the listener's loop ran every 100 ms
                state.remove(player.getUniqueId(), RUNNING);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

}
