package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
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
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Juggernaut (CLANS-220), the skill-specific override of Bulls Charge: the charge starts as Bulls Charge does (speed,
 * no knockback), but the first enemy hit isn't slowed. They are carried in front of the knight for up to
 * {@code carry} seconds instead. If the knight drives them into a wall while carrying them, they take the hit's
 * damage again and are stunned for {@code stun} seconds, and the carry ends.
 * <p>
 * The charge's own state is Bulls Charge's ({@link BullsChargeInteraction#RUNNING}), so its knockback guard (a
 * listener on the skill's own interaction, which every player's charge shares) still applies, and is held for the
 * whole carry. The carry itself is in the actor scope under {@link #CARRY} and moves on the tick input.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Bulls Charge is Bulls Charge.
 */
public class JuggernautInteraction extends SkillInteraction<BullsCharge> {

    /** The enemy being carried, if any. */
    static final ActorKey<Carry> CARRY = ActorKey.of("juggernaut:carry");

    /** How far in front of the knight the carried enemy is held, in blocks. */
    static final double AHEAD = 1.3;

    /** How hard the carried enemy is pulled to the spot in front of the knight, per tick. */
    private static final double PULL = 0.6;

    private final BullsChargeInteraction charge;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final DamageEventProcessor damage;
    @Getter
    private final double carrySeconds;
    @Getter
    private final double stunSeconds;
    private final List<SkillInteraction<BullsCharge>> background;

    /**
     * An enemy being carried.
     *
     * @param target the enemy
     * @param until  when the carry ends, in epoch millis
     * @param damage the damage of the hit that picked them up, dealt again on a wall slam
     */
    record Carry(@NotNull LivingEntity target, long until, double damage) {
    }

    @AssistedInject
    public JuggernautInteraction(@Assisted @NotNull BullsChargeInteraction charge, @NotNull SkillLevelService levels,
                                 @NotNull SkillCosts costs, @NotNull EffectManager effects,
                                 @NotNull ActorStateStore state, @NotNull DamageEventProcessor damage,
                                 @Assisted("carrySeconds") double carrySeconds,
                                 @Assisted("stunSeconds") double stunSeconds) {
        super(charge.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.charge = charge;
        this.effects = effects;
        this.state = state;
        this.damage = damage;
        this.carrySeconds = carrySeconds;
        this.stunSeconds = stunSeconds;
        this.background = List.of(new Hit(), new Struck(), new Carrying());
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull JuggernautInteraction create(@NotNull BullsChargeInteraction charge,
                                              @Assisted("carrySeconds") double carrySeconds,
                                              @Assisted("stunSeconds") double stunSeconds);
    }

    @Override
    public @NotNull List<SkillInteraction<BullsCharge>> getBackground() {
        return background;
    }

    /** The charge itself is Bulls Charge's; a carry left over from an earlier charge is dropped. */
    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        state.remove(player.getUniqueId(), CARRY);
        return charge.start(player, level, context);
    }

    /** @return the enemy {@code player} is carrying, if any */
    @Nullable LivingEntity carried(@NotNull Player player) {
        return state.get(player.getUniqueId(), CARRY).map(Carry::target).orElse(null);
    }

    /** The first melee hit while charging picks its target up instead of slowing them. */
    void hit(@NotNull Player damager, @NotNull DamageEvent event) {
        if (!event.isDamageeLiving() || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return;
        }
        if (!charge.running(damager) || state.get(damager.getUniqueId(), CARRY).isPresent()) {
            return;
        }
        if (charge.expire(damager)) {
            state.remove(damager.getUniqueId(), BullsChargeInteraction.RUNNING);
            return;
        }
        event.setKnockback(false);
        final LivingEntity target = event.getLivingDamagee();
        final long until = System.currentTimeMillis() + (long) (carrySeconds * 1000L);
        state.set(damager.getUniqueId(), CARRY, new Carry(target, until, event.getDamage()));
        // The charge's knockback guard holds for the whole carry
        state.set(damager.getUniqueId(), BullsChargeInteraction.RUNNING, until);

        damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 1.5F, 0.0F);
        damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.0F, 1.0F);
        final int level = levels.getEffectiveLevel(damager, skill);
        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
        if (target instanceof Player damaged) {
            UtilMessage.message(damaged, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                    Component.text(damager.getName(), NamedTextColor.YELLOW), name);
        }
        UtilMessage.message(damager, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), name);
    }

    /**
     * Moves the carried enemy along with the knight, slamming them if a wall is in the way, and ends a carry that ran
     * out, or a charge that ran out without a hit.
     */
    void carry(@NotNull Player player) {
        final Carry carry = state.get(player.getUniqueId(), CARRY).orElse(null);
        if (carry == null) {
            if (charge.expire(player)) {
                state.remove(player.getUniqueId(), BullsChargeInteraction.RUNNING);
            }
            return;
        }

        final LivingEntity target = carry.target();
        if (!target.isValid() || target.isDead() || target.getWorld() != player.getWorld()
                || System.currentTimeMillis() >= carry.until()) {
            drop(player);
            return;
        }

        final Location spot = ahead(player.getLocation(), AHEAD);
        if (isWall(spot)) {
            slam(player, carry);
            return;
        }
        final Vector pull = spot.toVector().subtract(target.getLocation().toVector()).multiply(PULL);
        target.setVelocity(pull.add(player.getVelocity()));
        target.setFallDistance(0);
    }

    /** The carried enemy hits a wall: the hit's damage again, a stun, and the carry ends. */
    void slam(@NotNull Player player, @NotNull Carry carry) {
        final LivingEntity target = carry.target();
        drop(player);
        damage.processDamageEvent(new DamageEvent(target, player, null, new SkillDamageCause(skill),
                carry.damage(), skill.getName()));
        effects.addEffect(target, player, EffectTypes.STUN, (long) (stunSeconds * 1000L));
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1.5F, 0.5F);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6F, 1.5F);
    }

    /** Ends the carry and the charge with it. */
    private void drop(@NotNull Player player) {
        state.remove(player.getUniqueId(), CARRY);
        state.remove(player.getUniqueId(), BullsChargeInteraction.RUNNING);
        effects.removeEffect(player, EffectTypes.SPEED, skill.getName());
    }

    /**
     * @return the spot {@code distance} blocks in front of {@code from} on the level
     */
    static @NotNull Location ahead(@NotNull Location from, double distance) {
        final Vector facing = from.getDirection().setY(0);
        if (facing.lengthSquared() < 1.0E-6) {
            facing.setX(0).setZ(1);
        }
        return from.clone().add(facing.normalize().multiply(distance));
    }

    /**
     * @return whether an enemy held at {@code feet} would be inside a solid block, at their feet or head
     */
    static boolean isWall(@NotNull Location feet) {
        final Block block = feet.getBlock();
        return block.getType().isSolid() || block.getRelative(0, 1, 0).getType().isSolid();
    }

    /** The charging knight lands a hit. */
    private final class Hit extends SkillInteraction<BullsCharge> {

        private Hit() {
            super(JuggernautInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH,
                    JuggernautInteraction.this.levels, JuggernautInteraction.this.costs);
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

    /** The charging knight is hit: no knockback, as for Bulls Charge. */
    private final class Struck extends SkillInteraction<BullsCharge> {

        private Struck() {
            super(JuggernautInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGH,
                    JuggernautInteraction.this.levels, JuggernautInteraction.this.costs);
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
                charge.struck(player, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** Every tick: the carry, and the expiry of a charge that hit nothing. */
    private final class Carrying extends SkillInteraction<BullsCharge> {

        private Carrying() {
            super(JuggernautInteraction.this.skill, InteractionInputs.TICK, JuggernautInteraction.this.levels,
                    JuggernautInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            carry(player);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
