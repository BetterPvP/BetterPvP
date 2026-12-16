package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.data.StampedeData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Stampede: each stretch of sprinting adds a speed stack up to the cap, and the next melee hit spends the stacks on
 * bonus damage and swaps vanilla knockback for its own. Taking a hit loses them.
 * <p>
 * The hit runs on damage dealt at {@code NORMAL} and the loss on damage taken at {@code HIGHEST}, where its listeners
 * ran. The sprint loop, which its updater ran every 200 ms, runs on the tick input every fourth tick. The stampede is
 * kept in the actor scope instead of a map (the skill ends it when it is unequipped). The bonus damage goes through
 * the stat lookup.
 */
@Singleton
public class StampedeInteraction extends SkillInteraction<Stampede> {

    /** The stampede in progress. */
    static final ActorKey<StampedeData> STAMPEDE = ActorKey.of("stampede:data");

    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<Stampede>> background;

    @Inject
    StampedeInteraction(Stampede skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                        ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.effects = effects;
        this.state = state;
        this.background = List.of(new Sprint(), new Struck());
    }

    @Override
    public @NotNull List<SkillInteraction<Stampede>> getBackground() {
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

    /** One step of the sprint loop. */
    void update(Player player, int level) {
        StampedeData data = state.get(player.getUniqueId(), STAMPEDE).orElse(null);
        if (data == null) {
            if (!player.isSprinting() || player.hasActiveItem()) {
                return;
            }
            data = startStampede(player);
        }

        final boolean sprinting = player.isSprinting() && !player.isInWater() && !player.hasActiveItem();
        if (!sprinting || player.isSneaking() || Footing.isInLiquid(player)) {
            removeSpeed(player);
            state.remove(player.getUniqueId(), STAMPEDE);
            return;
        }

        if (UtilTime.elapsed(data.getSprintTime(), (long) (skill.getDurationPerStack(level) * 1000L))
                && data.getSprintStrength() < skill.getMaxSpeedStrength()) {
            data.setSprintTime(System.currentTimeMillis());
            data.setSprintStrength(data.getSprintStrength() + 1);

            effects.addEffect(player, player, EffectTypes.SPEED, skill.getName(), data.getSprintStrength(), 2200, true);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_AMBIENT, 2.0F, 0.2F * data.getSprintStrength() + 1.2F);
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.brute.stampede.level",
                    Component.text(String.valueOf(data.getSprintStrength()), NamedTextColor.YELLOW));
            spawnParticles(player.getLocation(), (skill.getMaxSpeedStrength() + 2 + 3) * 2);
        }
        if (data.getSprintStrength() > 0) {
            effects.addEffect(player, player, EffectTypes.SPEED, skill.getName(), data.getSprintStrength(), 2200, true);
            spawnParticles(player.getLocation(), (data.getSprintStrength() + 3) * 2);
        }
    }

    /** A melee hit spends the stacks. */
    void hit(Player damager, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (damager.isSneaking()) return;

        final StampedeData data = state.get(damager.getUniqueId(), STAMPEDE).orElse(null);
        if (data == null || data.getSprintStrength() < 1) return;

        event.setKnockback(false);
        final int str = data.getSprintStrength();

        damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 1.0F, 1.5F);
        final double knockbackMultiplier = 0.5 + (skill.getBonusKnockback(level) * str);
        VelocityData velocityData = new VelocityData(UtilVelocity.getTrajectory2d(damager, event.getDamagee()),
                knockbackMultiplier, true, 0.0D, 0.4D, 1.0D, false);
        UtilVelocity.velocity(event.getDamagee(), damager, velocityData, VelocityType.KNOCKBACK);
        event.addModifier(new SkillDamageModifier.Flat(skill, skill.stat(damager, SkillStat.DAMAGE, skill.getDamage(level)) * str));

        restart(damager);
    }

    /** Taking a hit loses the stacks. */
    void struck(Player damagee) {
        restart(damagee);
    }

    private void restart(Player player) {
        removeSpeed(player);
        startStampede(player);
    }

    private StampedeData startStampede(Player player) {
        final StampedeData data = new StampedeData(System.currentTimeMillis(), 0);
        state.set(player.getUniqueId(), STAMPEDE, data);
        return data;
    }

    private void removeSpeed(Player player) {
        effects.removeEffect(player, EffectTypes.SPEED, skill.getName());
    }

    private void spawnParticles(Location location, int count) {
        for (int i = 0; i < count; i++) {
            Particle.ENTITY_EFFECT.builder()
                    .location(location.clone()
                            .add(UtilMath.randDouble(-0.2, 0.2), UtilMath.randDouble(0.0, 0.1), UtilMath.randDouble(-0.2, 0.2)))
                    .receivers(60)
                    .data(Color.WHITE)
                    .spawn();
        }
    }

    /** The sprint loop, every fourth tick. */
    private final class Sprint extends SkillInteraction<Stampede> {

        private Sprint() {
            super(StampedeInteraction.this.skill, InteractionInputs.TICK, StampedeInteraction.this.levels,
                    StampedeInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 4 == 0) {
                update(player, level);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** The brute is hit. */
    private final class Struck extends SkillInteraction<Stampede> {

        private Struck() {
            super(StampedeInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST,
                    StampedeInteraction.this.levels, StampedeInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            struck(player);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
